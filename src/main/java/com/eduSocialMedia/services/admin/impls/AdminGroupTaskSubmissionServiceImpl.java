package com.eduSocialMedia.services.admin.impls;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupTaskSubmissionConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionCreateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionFindDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionResponseDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionUpdateDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.GroupTaskSubmissionStatusEnum;
import com.eduSocialMedia.repositories.GroupTaskRepository;
import com.eduSocialMedia.repositories.GroupTaskSubmissionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskSubmissionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminGroupTaskSubmissionService;
import com.eduSocialMedia.utils.AuditChanges;

@Service
public class AdminGroupTaskSubmissionServiceImpl implements AdminGroupTaskSubmissionService {
  private final GroupTaskSubmissionConverter groupTaskSubmissionConverter;
  private final GroupTaskSubmissionRepository groupTaskSubmissionRepository;
  private final GroupTaskRepository groupTaskRepository;
  private final UserRepository userRepository;
  private final AuditLogService auditLogService;

  AdminGroupTaskSubmissionServiceImpl(GroupTaskSubmissionConverter groupTaskSubmissionConverter,
      GroupTaskSubmissionRepository groupTaskSubmissionRepository, GroupTaskRepository groupTaskRepository,
      UserRepository userRepository, AuditLogService auditLogService) {
    this.groupTaskSubmissionConverter = groupTaskSubmissionConverter;
    this.groupTaskSubmissionRepository = groupTaskSubmissionRepository;
    this.groupTaskRepository = groupTaskRepository;
    this.userRepository = userRepository;
    this.auditLogService = auditLogService;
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
    while (this.groupTaskSubmissionRepository.findBySlug(slug).isPresent()) {
      slug = baseSlug + "-" + counter;
      counter++;
    }
    return slug;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> create(GroupTaskSubmissionCreateDto createDto) {
    GroupTaskEntity groupTaskEntity = this.groupTaskRepository.findByIdAndIsDeletedFalse(createDto.getGroupTaskId())
        .orElse(null);
    if (groupTaskEntity == null) {
      return ResponseDto.notFound("Group task not found");
    }

    UserEntity userEntity = this.userRepository.findByIdAndIsDeletedFalse(createDto.getUserId()).orElse(null);
    if (userEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    if (this.groupTaskSubmissionRepository.existsByGroupTaskIdAndUserIdAndIsDeletedFalse(groupTaskEntity.getId(),
        userEntity.getId())) {
      return ResponseDto.badRequest(List.of("User already has a submission for this task"));
    }

    GroupTaskSubmissionEntity groupTaskSubmissionEntity = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionEntity(createDto);
    groupTaskSubmissionEntity.setGroupTask(groupTaskEntity);
    groupTaskSubmissionEntity.setUser(userEntity);
    groupTaskSubmissionEntity.setSlug(generateUniqueSlug(createDto.getName()));
    boolean late = groupTaskEntity.getDeadline() != null && LocalDateTime.now().isAfter(groupTaskEntity.getDeadline());
    groupTaskSubmissionEntity.setStatus(late ? GroupTaskSubmissionStatusEnum.LATE
        : GroupTaskSubmissionStatusEnum.SUBMITTED);

    groupTaskSubmissionEntity = this.groupTaskSubmissionRepository.save(groupTaskSubmissionEntity);

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(groupTaskSubmissionEntity);
    return ResponseDto.created(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> update(Long id,
      GroupTaskSubmissionUpdateDto updateDto) {
    GroupTaskSubmissionEntity groupTaskSubmissionEntity = this.groupTaskSubmissionRepository
        .findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupTaskSubmissionEntity == null) {
      return ResponseDto.notFound("Group task submission not found");
    }
    AuditChanges changes = AuditChanges.between(updateDto, groupTaskSubmissionEntity);

    // Checked before touching the entity: changes to it would be committed even when an error is returned
    Long targetTaskId = updateDto.getGroupTaskId() != null ? updateDto.getGroupTaskId()
        : groupTaskSubmissionEntity.getGroupTask().getId();
    Long targetUserId = updateDto.getUserId() != null ? updateDto.getUserId()
        : groupTaskSubmissionEntity.getUser().getId();
    boolean reassigned = !targetTaskId.equals(groupTaskSubmissionEntity.getGroupTask().getId())
        || !targetUserId.equals(groupTaskSubmissionEntity.getUser().getId());
    if (reassigned
        && this.groupTaskSubmissionRepository.existsByGroupTaskIdAndUserIdAndIsDeletedFalse(targetTaskId, targetUserId)) {
      return ResponseDto.badRequest(List.of("User already has a submission for this task"));
    }

    if (updateDto.getName() != null && !updateDto.getName().trim().isEmpty()
        && !updateDto.getName().equals(groupTaskSubmissionEntity.getName())) {
      groupTaskSubmissionEntity.setSlug(generateUniqueSlug(updateDto.getName()));
    }

    if (updateDto.getGroupTaskId() != null) {
      GroupTaskEntity groupTaskEntity = this.groupTaskRepository.findByIdAndIsDeletedFalse(updateDto.getGroupTaskId())
          .orElse(null);
      if (groupTaskEntity == null) {
        return ResponseDto.notFound("Group task not found");
      }
      groupTaskSubmissionEntity.setGroupTask(groupTaskEntity);
    }

    if (updateDto.getUserId() != null) {
      UserEntity userEntity = this.userRepository.findByIdAndIsDeletedFalse(updateDto.getUserId()).orElse(null);
      if (userEntity == null) {
        return ResponseDto.notFound("User not found");
      }
      groupTaskSubmissionEntity.setUser(userEntity);
    }

    this.groupTaskSubmissionConverter.copyToGroupTaskSubmissionEntity(updateDto, groupTaskSubmissionEntity);

    groupTaskSubmissionEntity = this.groupTaskSubmissionRepository.save(groupTaskSubmissionEntity);
    this.auditLogService.recordUpdate(AuditTargetEnum.GROUP_TASK_SUBMISSION, groupTaskSubmissionEntity.getId(),
        groupTaskSubmissionEntity.getName(), changes);

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(groupTaskSubmissionEntity);
    return ResponseDto.success(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    GroupTaskSubmissionEntity groupTaskSubmissionEntity = this.groupTaskSubmissionRepository
        .findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupTaskSubmissionEntity == null) {
      return ResponseDto.notFound("Group task submission not found");
    }

    groupTaskSubmissionEntity.setIsDeleted(true);
    this.groupTaskSubmissionRepository.save(groupTaskSubmissionEntity);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.GROUP_TASK_SUBMISSION,
        groupTaskSubmissionEntity.getId(),
        groupTaskSubmissionEntity.getName(), null);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupTaskSubmissionResponseDto>>> find(
      GroupTaskSubmissionFindDto query, Pageable pageable) {
    Specification<GroupTaskSubmissionEntity> spec = this.groupTaskSubmissionRepository.hasCriteria(query);
    Page<GroupTaskSubmissionEntity> pageResult = this.groupTaskSubmissionRepository.findAll(spec, pageable);

    List<GroupTaskSubmissionEntity> items = pageResult.getContent();

    List<GroupTaskSubmissionResponseDto> responseDtos = items.stream()
        .map(item -> this.groupTaskSubmissionConverter.toGroupTaskSubmissionResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(pageResult, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> findById(Long id) {
    GroupTaskSubmissionEntity groupTaskSubmissionEntity = this.groupTaskSubmissionRepository
        .findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupTaskSubmissionEntity == null) {
      return ResponseDto.notFound("Group task submission not found");
    }

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(groupTaskSubmissionEntity);
    return ResponseDto.success(responseDto);
  }
}
