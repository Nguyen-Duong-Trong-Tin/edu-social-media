package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupMemberConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminGroupMemberService;

/**
 * Admins manage members of any group with any role, e.g. to give an existing or admin-created group its owner.
 */
@Service("adminGroupMemberServiceImpl")
public class AdminGroupMemberServiceImpl implements AdminGroupMemberService {
  private final GroupMemberConverter groupMemberConverter;
  private final GroupMemberRepository groupMemberRepository;
  private final GroupRepository groupRepository;
  private final UserRepository userRepository;

  AdminGroupMemberServiceImpl(GroupMemberConverter groupMemberConverter, GroupMemberRepository groupMemberRepository,
      GroupRepository groupRepository, UserRepository userRepository) {
    this.groupMemberConverter = groupMemberConverter;
    this.groupMemberRepository = groupMemberRepository;
    this.groupRepository = groupRepository;
    this.userRepository = userRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(Long groupId) {
    if (this.groupRepository.findByIdAndIsDeletedFalse(groupId).isEmpty()) {
      return ResponseDto.notFound("Group not found");
    }

    List<GroupMemberResponseDto> responseDtos = this.groupMemberRepository.findAllByGroupIdOrderByIdAsc(groupId)
        .stream().map(member -> this.groupMemberConverter.toGroupMemberResponseDto(member)).toList();
    return ResponseDto.success(responseDtos);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(Long groupId, GroupMemberCreateDto createDto) {
    GroupEntity group = this.groupRepository.findByIdAndIsDeletedFalse(groupId).orElse(null);
    if (group == null) {
      return ResponseDto.notFound("Group not found");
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
      GroupMemberUpdateDto updateDto) {
    GroupMemberEntity member = this.groupMemberRepository.findByGroupIdAndUserId(groupId, userId).orElse(null);
    if (member == null) {
      return ResponseDto.notFound("Group member not found");
    }

    member.setRole(updateDto.getRole());
    member = this.groupMemberRepository.save(member);

    return ResponseDto.success(this.groupMemberConverter.toGroupMemberResponseDto(member));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long groupId, Long userId) {
    GroupMemberEntity member = this.groupMemberRepository.findByGroupIdAndUserId(groupId, userId).orElse(null);
    if (member == null) {
      return ResponseDto.notFound("Group member not found");
    }

    this.groupMemberRepository.delete(member);
    return ResponseDto.success(null);
  }
}
