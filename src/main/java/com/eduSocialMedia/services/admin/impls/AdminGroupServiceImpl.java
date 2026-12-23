package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groups.GroupCreateDto;
import com.eduSocialMedia.dtos.groups.GroupFindDto;
import com.eduSocialMedia.dtos.groups.GroupResponseDto;
import com.eduSocialMedia.dtos.groups.GroupSummaryDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.GroupTaskRepository;
import com.eduSocialMedia.repositories.GroupTopicRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupTopicEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminGroupService;
import com.eduSocialMedia.utils.AdminDeletionUtil;
import com.eduSocialMedia.utils.AuditChanges;

@Service
public class AdminGroupServiceImpl implements AdminGroupService {
  private final GroupConverter groupConverter;
  private final GroupRepository groupRepository;
  private final GroupTopicRepository groupTopicRepository;
  private final AuditLogService auditLogService;
  private final AdminDeletionUtil adminDeletionUtil;
  private final GroupMemberRepository groupMemberRepository;
  private final GroupArticleRepository groupArticleRepository;
  private final GroupTaskRepository groupTaskRepository;
  private final MeetingRepository meetingRepository;

  AdminGroupServiceImpl(GroupConverter groupConverter, GroupRepository groupRepository,
      GroupTopicRepository groupTopicRepository, AuditLogService auditLogService, AdminDeletionUtil adminDeletionUtil,
      GroupMemberRepository groupMemberRepository, GroupArticleRepository groupArticleRepository,
      GroupTaskRepository groupTaskRepository, MeetingRepository meetingRepository) {
    this.groupConverter = groupConverter;
    this.groupRepository = groupRepository;
    this.groupTopicRepository = groupTopicRepository;
    this.auditLogService = auditLogService;
    this.adminDeletionUtil = adminDeletionUtil;
    this.groupMemberRepository = groupMemberRepository;
    this.groupArticleRepository = groupArticleRepository;
    this.groupTaskRepository = groupTaskRepository;
    this.meetingRepository = meetingRepository;
  }

  private String generateSlug(String name) {
    if (name == null) {
      return "";
    }
    String temp = name.toLowerCase().trim()
        .replaceAll("[^a-z0-9\\s-]", "")
        .replaceAll("[\\s-]+", "-");
    if (temp.startsWith("-")) {
      temp = temp.substring(1);
    }
    if (temp.endsWith("-")) {
      temp = temp.substring(0, temp.length() - 1);
    }
    return temp;
  }

  private String generateUniqueSlug(String name) {
    String baseSlug = generateSlug(name);
    String slug = baseSlug;
    int counter = 1;
    while (this.groupRepository.findBySlug(slug).isPresent()) {
      slug = baseSlug + "-" + counter;
      counter++;
    }
    return slug;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupResponseDto>> create(GroupCreateDto groupCreateDto) {
    GroupEntity groupEntityExistsName = this.groupRepository.findByNameAndIsDeletedFalse(groupCreateDto.getName())
        .orElse(null);
    if (groupEntityExistsName != null) {
      return ResponseDto.badRequest(List.of("Group name already exists"));
    }

    GroupTopicEntity groupTopic = this.groupTopicRepository.findById(groupCreateDto.getGroupTopicId()).orElse(null);
    if (groupTopic == null) {
      return ResponseDto.notFound("Group topic not found");
    }

    GroupEntity groupEntity = this.groupConverter.toGroupEntity(groupCreateDto);
    groupEntity.setGroupTopic(groupTopic);
    groupEntity.setSlug(generateUniqueSlug(groupCreateDto.getName()));

    groupEntity = this.groupRepository.save(groupEntity);
    this.auditLogService.record(AuditActionEnum.CREATE, AuditTargetEnum.GROUP, groupEntity.getId(),
        groupEntity.getName(), null);

    GroupResponseDto groupResponseDto = this.groupConverter.toGroupResponseDto(groupEntity);
    return ResponseDto.created(groupResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupResponseDto>> update(Long id, GroupUpdateDto groupUpdateDto) {
    GroupEntity groupEntity = this.groupRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupEntity == null) {
      return ResponseDto.notFound("Group not found");
    }
    AuditChanges changes = AuditChanges.between(groupUpdateDto, groupEntity);

    if (groupUpdateDto.getName() != null && !groupUpdateDto.getName().trim().isEmpty()
        && !groupUpdateDto.getName().equals(groupEntity.getName())) {
      GroupEntity groupEntityExistsName = this.groupRepository.findByNameAndIsDeletedFalse(groupUpdateDto.getName())
          .orElse(null);
      if (groupEntityExistsName != null) {
        return ResponseDto.badRequest(List.of("Group name already exists"));
      }
      groupEntity.setSlug(generateUniqueSlug(groupUpdateDto.getName()));
    }

    if (groupUpdateDto.getGroupTopicId() != null) {
      GroupTopicEntity groupTopic = this.groupTopicRepository.findById(groupUpdateDto.getGroupTopicId()).orElse(null);
      if (groupTopic == null) {
        return ResponseDto.notFound("Group topic not found");
      }
      groupEntity.setGroupTopic(groupTopic);
    }

    this.groupConverter.copyToGroupEntity(groupUpdateDto, groupEntity);

    groupEntity = this.groupRepository.save(groupEntity);
    this.auditLogService.recordUpdate(AuditTargetEnum.GROUP, groupEntity.getId(), groupEntity.getName(), changes);

    GroupResponseDto groupResponseDto = this.groupConverter.toGroupResponseDto(groupEntity);
    return ResponseDto.success(groupResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    GroupEntity groupEntity = this.groupRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupEntity == null) {
      return ResponseDto.notFound("Group not found");
    }

    this.adminDeletionUtil.markDeleted(groupEntity);
    this.groupRepository.save(groupEntity);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.GROUP, groupEntity.getId(),
        groupEntity.getName(), null);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupResponseDto>>> find(GroupFindDto query,
      Pageable pageable) {
    Specification<GroupEntity> spec = this.groupRepository.hasCriteria(query);
    Page<GroupEntity> groupPage = this.groupRepository.findAll(spec, pageable);

    List<GroupEntity> items = groupPage.getContent();

    List<GroupResponseDto> responseDtos = items.stream()
        .map(item -> this.groupConverter.toGroupResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(groupPage, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupResponseDto>> findById(Long id) {
    GroupEntity groupEntity = this.groupRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupEntity == null) {
      return ResponseDto.notFound("Group not found");
    }

    GroupResponseDto groupResponseDto = this.groupConverter.toGroupResponseDto(groupEntity);
    return ResponseDto.success(groupResponseDto);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupSummaryDto>> findSummary(Long id) {
    if (this.groupRepository.findByIdAndIsDeletedFalse(id).isEmpty()) {
      return ResponseDto.notFound("Group not found");
    }

    return ResponseDto.success(GroupSummaryDto.builder()
        .memberCount(this.groupMemberRepository.countByGroupIdAndStatus(id, GroupMemberStatusEnum.APPROVED))
        .pendingMemberCount(this.groupMemberRepository.countByGroupIdAndStatus(id, GroupMemberStatusEnum.PENDING))
        .articleCount(this.groupArticleRepository.countByGroupIdAndIsDeletedFalse(id))
        .taskCount(this.groupTaskRepository.countByGroupIdAndIsDeletedFalse(id))
        .meetingCount(this.meetingRepository.countByGroupIdAndIsDeletedFalse(id))
        .build());
  }
}
