package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.UserArticleConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.userArticles.UserArticleCreateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleFindDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleResponseDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleUpdateDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminUserArticleService;
import com.eduSocialMedia.utils.AdminDeletionUtil;
import com.eduSocialMedia.utils.AuditChanges;

@Service("adminUserArticleServiceImpl")
public class AdminUserArticleServiceImpl implements AdminUserArticleService {
  private final UserArticleConverter userArticleConverter;
  private final UserArticleRepository userArticleRepository;
  private final UserRepository userRepository;
  private final AuditLogService auditLogService;
  private final AdminDeletionUtil adminDeletionUtil;

  AdminUserArticleServiceImpl(UserArticleConverter userArticleConverter, UserArticleRepository userArticleRepository,
      UserRepository userRepository, AuditLogService auditLogService, AdminDeletionUtil adminDeletionUtil) {
    this.userArticleConverter = userArticleConverter;
    this.userArticleRepository = userArticleRepository;
    this.userRepository = userRepository;
    this.auditLogService = auditLogService;
    this.adminDeletionUtil = adminDeletionUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<UserArticleResponseDto>> create(UserArticleCreateDto createDto) {
    UserEntity user = this.userRepository.findByIdAndIsDeletedFalse(createDto.getUserId()).orElse(null);
    if (user == null) {
      return ResponseDto.notFound("User not found");
    }

    UserArticleEntity entity = this.userArticleConverter.toUserArticleEntity(createDto);
    entity.setUser(user);

    entity = this.userArticleRepository.save(entity);
    this.auditLogService.record(AuditActionEnum.CREATE, AuditTargetEnum.USER_ARTICLE, entity.getId(),
        entity.getContent(), null);

    UserArticleResponseDto responseDto = this.userArticleConverter.toUserArticleResponseDto(entity);
    return ResponseDto.created(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<UserArticleResponseDto>> update(Long id, UserArticleUpdateDto updateDto) {
    UserArticleEntity entity = this.userArticleRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("User article not found");
    }
    AuditChanges changes = AuditChanges.between(updateDto, entity);



    if (updateDto.getUserId() != null) {
      UserEntity user = this.userRepository.findByIdAndIsDeletedFalse(updateDto.getUserId()).orElse(null);
      if (user == null) {
        return ResponseDto.notFound("User not found");
      }
      entity.setUser(user);
    }

    this.userArticleConverter.copyToUserArticleEntity(updateDto, entity);

    entity = this.userArticleRepository.save(entity);
    this.auditLogService.recordUpdate(AuditTargetEnum.USER_ARTICLE, entity.getId(), entity.getContent(), changes);

    UserArticleResponseDto responseDto = this.userArticleConverter.toUserArticleResponseDto(entity);
    return ResponseDto.success(responseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    UserArticleEntity entity = this.userArticleRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("User article not found");
    }

    this.adminDeletionUtil.markDeleted(entity);
    this.userArticleRepository.save(entity);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.USER_ARTICLE, entity.getId(),
        entity.getContent(), null);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<UserArticleResponseDto>>> find(UserArticleFindDto query,
      Pageable pageable) {
    Specification<UserArticleEntity> spec = this.userArticleRepository.hasCriteria(query);
    Page<UserArticleEntity> pageResult = this.userArticleRepository.findAll(spec, pageable);

    List<UserArticleEntity> items = pageResult.getContent();

    List<UserArticleResponseDto> responseDtos = items.stream()
        .map(item -> this.userArticleConverter.toUserArticleResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(pageResult, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<UserArticleResponseDto>> findById(Long id) {
    UserArticleEntity entity = this.userArticleRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("User article not found");
    }

    UserArticleResponseDto responseDto = this.userArticleConverter.toUserArticleResponseDto(entity);
    return ResponseDto.success(responseDto);
  }


}
