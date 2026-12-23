package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupArticleConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleCreateDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleFindDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleResponseDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleUpdateDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminGroupArticleService;
import com.eduSocialMedia.utils.AdminDeletionUtil;
import com.eduSocialMedia.utils.AuditChanges;

@Service("adminGroupArticleServiceImpl")
public class AdminGroupArticleServiceImpl implements AdminGroupArticleService {
  private final GroupArticleConverter groupArticleConverter;
  private final GroupArticleRepository groupArticleRepository;
  private final GroupRepository groupRepository;
  private final AuditLogService auditLogService;
  private final AdminDeletionUtil adminDeletionUtil;

  AdminGroupArticleServiceImpl(GroupArticleConverter groupArticleConverter,
      GroupArticleRepository groupArticleRepository, GroupRepository groupRepository, AuditLogService auditLogService,
      AdminDeletionUtil adminDeletionUtil) {
    this.groupArticleConverter = groupArticleConverter;
    this.groupArticleRepository = groupArticleRepository;
    this.groupRepository = groupRepository;
    this.auditLogService = auditLogService;
    this.adminDeletionUtil = adminDeletionUtil;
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
    while (this.groupArticleRepository.findBySlug(slug).isPresent()) {
      slug = baseSlug + "-" + counter;
      counter++;
    }
    return slug;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> create(GroupArticleCreateDto createDto) {
    GroupEntity groupEntity = this.groupRepository.findByIdAndIsDeletedFalse(createDto.getGroupId()).orElse(null);
    if (groupEntity == null) {
      return ResponseDto.notFound("Group not found");
    }

    GroupArticleEntity groupArticleEntity = this.groupArticleConverter.toGroupArticleEntity(createDto);
    groupArticleEntity.setGroup(groupEntity);
    groupArticleEntity.setSlug(generateUniqueSlug(createDto.getName()));

    groupArticleEntity = this.groupArticleRepository.save(groupArticleEntity);
    this.auditLogService.record(AuditActionEnum.CREATE, AuditTargetEnum.GROUP_ARTICLE, groupArticleEntity.getId(),
        groupArticleEntity.getName(), null);

    GroupArticleResponseDto responseDto = this.groupArticleConverter.toGroupArticleResponseDto(groupArticleEntity);
    return ResponseDto.created(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> update(Long id, GroupArticleUpdateDto updateDto) {
    GroupArticleEntity groupArticleEntity = this.groupArticleRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupArticleEntity == null) {
      return ResponseDto.notFound("Group article not found");
    }
    AuditChanges changes = AuditChanges.between(updateDto, groupArticleEntity);

    if (updateDto.getName() != null && !updateDto.getName().trim().isEmpty()
        && !updateDto.getName().equals(groupArticleEntity.getName())) {
      groupArticleEntity.setSlug(generateUniqueSlug(updateDto.getName()));
    }

    if (updateDto.getGroupId() != null) {
      GroupEntity groupEntity = this.groupRepository.findByIdAndIsDeletedFalse(updateDto.getGroupId()).orElse(null);
      if (groupEntity == null) {
        return ResponseDto.notFound("Group not found");
      }
      groupArticleEntity.setGroup(groupEntity);
    }

    this.groupArticleConverter.copyToGroupArticleEntity(updateDto, groupArticleEntity);

    groupArticleEntity = this.groupArticleRepository.save(groupArticleEntity);
    this.auditLogService.recordUpdate(AuditTargetEnum.GROUP_ARTICLE, groupArticleEntity.getId(),
        groupArticleEntity.getName(),
        changes);

    GroupArticleResponseDto responseDto = this.groupArticleConverter.toGroupArticleResponseDto(groupArticleEntity);
    return ResponseDto.success(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    GroupArticleEntity groupArticleEntity = this.groupArticleRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (groupArticleEntity == null) {
      return ResponseDto.notFound("Group article not found");
    }

    this.adminDeletionUtil.markDeleted(groupArticleEntity);
    this.groupArticleRepository.save(groupArticleEntity);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.GROUP_ARTICLE, groupArticleEntity.getId(),
        groupArticleEntity.getName(), null);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupArticleResponseDto>>> find(GroupArticleFindDto query,
      Pageable pageable) {
    Specification<GroupArticleEntity> spec = this.groupArticleRepository.hasCriteria(query);
    Page<GroupArticleEntity> pageResult = this.groupArticleRepository.findAll(spec, pageable);

    List<GroupArticleEntity> items = pageResult.getContent();

    List<GroupArticleResponseDto> responseDtos = items.stream()
        .map(item -> this.groupArticleConverter.toGroupArticleResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(pageResult, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> findById(Long id) {
    GroupArticleEntity entity = this.groupArticleRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Group article not found");
    }

    GroupArticleResponseDto responseDto = this.groupArticleConverter.toGroupArticleResponseDto(entity);
    return ResponseDto.success(responseDto);
  }
}
