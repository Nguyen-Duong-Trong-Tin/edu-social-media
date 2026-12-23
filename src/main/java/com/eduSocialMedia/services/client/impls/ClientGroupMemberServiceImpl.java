package com.eduSocialMedia.services.client.impls;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupMemberConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientGroupMemberService;
import com.eduSocialMedia.utils.GroupMembershipUtil;

/**
 * Group members as seen by users: members can list them, only the owner adds, changes or removes them,
 * and any non-owner member can leave. Owners are assigned by an admin.
 */
@Service
public class ClientGroupMemberServiceImpl implements ClientGroupMemberService {
  private final GroupMemberConverter groupMemberConverter;
  private final GroupMemberRepository groupMemberRepository;
  private final GroupRepository groupRepository;
  private final UserRepository userRepository;
  private final GroupMembershipUtil groupMembershipUtil;

  ClientGroupMemberServiceImpl(GroupMemberConverter groupMemberConverter, GroupMemberRepository groupMemberRepository,
      GroupRepository groupRepository, UserRepository userRepository, GroupMembershipUtil groupMembershipUtil) {
    this.groupMemberConverter = groupMemberConverter;
    this.groupMemberRepository = groupMemberRepository;
    this.groupRepository = groupRepository;
    this.userRepository = userRepository;
    this.groupMembershipUtil = groupMembershipUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(Long groupId, UserEntity me) {
    if (this.groupRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(groupId).isEmpty()) {
      return ResponseDto.notFound("Group not found");
    }

    if (!this.groupMembershipUtil.isMember(groupId, me.getId())) {
      return ResponseDto.forbidden(List.of("Only group members can see the member list"));
    }

    List<GroupMemberResponseDto> responseDtos = this.groupMemberRepository.findAllByGroupIdOrderByIdAsc(groupId)
        .stream().map(member -> this.groupMemberConverter.toGroupMemberResponseDto(member)).toList();
    return ResponseDto.success(responseDtos);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(Long groupId, GroupMemberCreateDto createDto,
      UserEntity me) {
    GroupEntity group = this.groupRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(groupId).orElse(null);
    if (group == null) {
      return ResponseDto.notFound("Group not found");
    }

    if (!this.groupMembershipUtil.isOwner(groupId, me.getId())) {
      return ResponseDto.forbidden(List.of("Only the group owner can add members"));
    }

    if (createDto.getRole() == GroupMemberRoleEnum.OWNER) {
      return ResponseDto.badRequest(List.of("Owners can only add teachers or members"));
    }

    UserEntity user = this.userRepository.findByIdAndIsDeletedFalse(createDto.getUserId()).orElse(null);
    if (user == null) {
      return ResponseDto.notFound("User not found");
    }

    if (this.groupMemberRepository.findByGroupIdAndUserId(groupId, user.getId()).isPresent()) {
      return ResponseDto.badRequest(List.of("User is already a member of this group"));
    }

    GroupMemberEntity member = GroupMemberEntity.builder()
        .group(group)
        .user(user)
        .role(createDto.getRole())
        .status(GroupMemberStatusEnum.APPROVED)
        .build();
    member = this.groupMemberRepository.save(member);

    return ResponseDto.created(this.groupMemberConverter.toGroupMemberResponseDto(member));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> update(Long groupId, Long userId,
      GroupMemberUpdateDto updateDto, UserEntity me) {
    if (this.groupRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(groupId).isEmpty()) {
      return ResponseDto.notFound("Group not found");
    }
    if (!this.groupMembershipUtil.isOwner(groupId, me.getId())) {
      return ResponseDto.forbidden(List.of("Only the group owner can change member roles"));
    }

    GroupMemberEntity member = this.groupMemberRepository.findByGroupIdAndUserId(groupId, userId).orElse(null);
    if (member == null) {
      return ResponseDto.notFound("Group member not found");
    }

    if (member.getRole() == GroupMemberRoleEnum.OWNER || updateDto.getRole() == GroupMemberRoleEnum.OWNER) {
      return ResponseDto.badRequest(List.of("Ownership can only be changed by an admin"));
    }

    member.setRole(updateDto.getRole());
    member = this.groupMemberRepository.save(member);

    return ResponseDto.success(this.groupMemberConverter.toGroupMemberResponseDto(member));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long groupId, Long userId, UserEntity me) {
    if (this.groupRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(groupId).isEmpty()) {
      return ResponseDto.notFound("Group not found");
    }
    GroupMemberEntity member = this.groupMemberRepository.findByGroupIdAndUserId(groupId, userId).orElse(null);
    if (member == null) {
      return ResponseDto.notFound("Group member not found");
    }

    if (member.getRole() == GroupMemberRoleEnum.OWNER) {
      return ResponseDto.badRequest(List.of("The group owner cannot leave or be removed"));
    }

    // The owner removes others; anyone else may only remove themselves (leave the group)
    boolean leaving = userId.equals(me.getId());
    if (!leaving && !this.groupMembershipUtil.isOwner(groupId, me.getId())) {
      return ResponseDto.forbidden(List.of("Only the group owner can remove members"));
    }

    this.groupMemberRepository.delete(member);
    return ResponseDto.success(null);
  }
}
