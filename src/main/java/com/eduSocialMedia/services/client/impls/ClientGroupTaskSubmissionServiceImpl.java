package com.eduSocialMedia.services.client.impls;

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
import com.eduSocialMedia.dtos.groupTaskSubmissions.ClientGroupTaskSubmissionCreateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.ClientGroupTaskSubmissionUpdateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionFindDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionGradeDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionResponseDto;
import com.eduSocialMedia.enums.GroupTaskSubmissionStatusEnum;
import com.eduSocialMedia.repositories.GroupTaskRepository;
import com.eduSocialMedia.repositories.GroupTaskSubmissionRepository;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskSubmissionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientGroupTaskSubmissionService;
import com.eduSocialMedia.utils.GroupMembershipUtil;

@Service
public class ClientGroupTaskSubmissionServiceImpl implements ClientGroupTaskSubmissionService {
  private final GroupTaskSubmissionConverter groupTaskSubmissionConverter;
  private final GroupTaskSubmissionRepository groupTaskSubmissionRepository;
  private final GroupTaskRepository groupTaskRepository;
  private final GroupMembershipUtil groupMembershipUtil;

  ClientGroupTaskSubmissionServiceImpl(GroupTaskSubmissionConverter groupTaskSubmissionConverter,
      GroupTaskSubmissionRepository groupTaskSubmissionRepository, GroupTaskRepository groupTaskRepository,
      GroupMembershipUtil groupMembershipUtil) {
    this.groupTaskSubmissionConverter = groupTaskSubmissionConverter;
    this.groupTaskSubmissionRepository = groupTaskSubmissionRepository;
    this.groupTaskRepository = groupTaskRepository;
    this.groupMembershipUtil = groupMembershipUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> create(
      ClientGroupTaskSubmissionCreateDto createDto, UserEntity me) {
    GroupTaskEntity groupTask = this.groupTaskRepository.findByIdAndIsDeletedFalse(createDto.getGroupTaskId())
        .orElse(null);
    if (groupTask == null) {
      return ResponseDto.notFound("Group task not found");
    }

    if (this.groupTaskSubmissionRepository.existsByGroupTaskIdAndUserIdAndIsDeletedFalse(groupTask.getId(),
        me.getId())) {
      return ResponseDto.badRequest(List.of("You have already submitted this task"));
    }

    GroupTaskSubmissionEntity entity = this.groupTaskSubmissionConverter.toGroupTaskSubmissionEntity(createDto);
    entity.setGroupTask(groupTask);
    entity.setUser(me);
    entity.setSlug(generateUniqueSlug(createDto.getName()));
    entity.setStatus(isPastDeadline(groupTask) ? GroupTaskSubmissionStatusEnum.LATE
        : GroupTaskSubmissionStatusEnum.SUBMITTED);

    entity = this.groupTaskSubmissionRepository.save(entity);

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(entity);
    return ResponseDto.created(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> update(Long id,
      ClientGroupTaskSubmissionUpdateDto updateDto, UserEntity me) {
    GroupTaskSubmissionEntity entity = this.groupTaskSubmissionRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Group task submission not found");
    }

    if (!entity.getUser().getId().equals(me.getId())) {
      return ResponseDto.forbidden();
    }

    if (entity.getStatus() == GroupTaskSubmissionStatusEnum.GRADED) {
      return ResponseDto.badRequest(List.of("A graded submission cannot be changed"));
    }

    if (updateDto.getName() != null && !updateDto.getName().trim().isEmpty()
        && !updateDto.getName().equals(entity.getName())) {
      entity.setSlug(generateUniqueSlug(updateDto.getName()));
    }

    this.groupTaskSubmissionConverter.copyToGroupTaskSubmissionEntity(updateDto, entity);

    // Changing the work after the deadline makes it late
    if (isPastDeadline(entity.getGroupTask())) {
      entity.setStatus(GroupTaskSubmissionStatusEnum.LATE);
    }

    entity = this.groupTaskSubmissionRepository.save(entity);

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(entity);
    return ResponseDto.success(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id, UserEntity me) {
    GroupTaskSubmissionEntity entity = this.groupTaskSubmissionRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Group task submission not found");
    }

    if (!entity.getUser().getId().equals(me.getId())) {
      return ResponseDto.forbidden();
    }

    if (entity.getStatus() == GroupTaskSubmissionStatusEnum.GRADED) {
      return ResponseDto.badRequest(List.of("A graded submission cannot be deleted"));
    }

    entity.setIsDeleted(true);
    this.groupTaskSubmissionRepository.save(entity);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupTaskSubmissionResponseDto>>> find(
      GroupTaskSubmissionFindDto query, Pageable pageable, UserEntity me) {
    // Own submissions, plus those of groups the user grades in
    Specification<GroupTaskSubmissionEntity> spec = this.groupTaskSubmissionRepository.hasCriteria(query)
        .and(this.groupTaskSubmissionRepository.isVisibleTo(me.getId()));
    Page<GroupTaskSubmissionEntity> pageResult = this.groupTaskSubmissionRepository.findAll(spec, pageable);

    int page = pageResult.getNumber();
    int size = pageResult.getSize();
    int totalPages = pageResult.getTotalPages();
    List<GroupTaskSubmissionEntity> items = pageResult.getContent();

    List<GroupTaskSubmissionResponseDto> responseDtos = items.stream()
        .map(item -> this.groupTaskSubmissionConverter.toGroupTaskSubmissionResponseDto(item)).toList();

    ResponseSpecification<GroupTaskSubmissionResponseDto> specResult = ResponseSpecification
        .<GroupTaskSubmissionResponseDto>builder()
        .page(page)
        .size(size)
        .totalPages(totalPages)
        .items(responseDtos)
        .build();

    return ResponseDto.success(specResult);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> findById(Long id, UserEntity me) {
    GroupTaskSubmissionEntity entity = this.groupTaskSubmissionRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    // A submission the user may not see is reported as missing, same as in find
    if (entity == null || (!entity.getUser().getId().equals(me.getId()) && !canGrade(entity, me))) {
      return ResponseDto.notFound("Group task submission not found");
    }

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(entity);
    return ResponseDto.success(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTaskSubmissionResponseDto>> grade(Long id,
      GroupTaskSubmissionGradeDto gradeDto, UserEntity me) {
    GroupTaskSubmissionEntity entity = this.groupTaskSubmissionRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Group task submission not found");
    }

    if (!canGrade(entity, me)) {
      return ResponseDto.forbidden(List.of("Only the group owner or teachers can grade submissions"));
    }

    if (entity.getUser().getId().equals(me.getId())) {
      return ResponseDto.badRequest(List.of("You cannot grade your own submission"));
    }

    entity.setScore(gradeDto.getScore());
    entity.setGradedAt(LocalDateTime.now());
    entity.setGradedBy(me);
    entity.setStatus(GroupTaskSubmissionStatusEnum.GRADED);

    entity = this.groupTaskSubmissionRepository.save(entity);

    GroupTaskSubmissionResponseDto responseDto = this.groupTaskSubmissionConverter
        .toGroupTaskSubmissionResponseDto(entity);
    return ResponseDto.success(responseDto);
  }

  private boolean canGrade(GroupTaskSubmissionEntity entity, UserEntity me) {
    return this.groupMembershipUtil.canManageTasks(entity.getGroupTask().getGroup().getId(), me.getId());
  }

  private boolean isPastDeadline(GroupTaskEntity groupTask) {
    return groupTask.getDeadline() != null && LocalDateTime.now().isAfter(groupTask.getDeadline());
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
}
