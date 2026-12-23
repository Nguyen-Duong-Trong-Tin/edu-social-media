package com.eduSocialMedia.services.admin.impls;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.AnnouncementConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.announcements.AnnouncementFindDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementResponseDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementSaveDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.AnnouncementRepository;
import com.eduSocialMedia.repositories.entities.AnnouncementEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminAnnouncementService;
import com.eduSocialMedia.utils.ActiveAnnouncementUtil;
import com.eduSocialMedia.utils.AuditChanges;
import com.eduSocialMedia.utils.CurrentAccountUtil;
import com.eduSocialMedia.utils.QueryUtil;
import com.eduSocialMedia.utils.TransactionUtil;

import jakarta.persistence.criteria.Predicate;

@Service
public class AdminAnnouncementServiceImpl implements AdminAnnouncementService {
  private static final Set<String> SORTABLE = Set.of("startsAt", "endsAt", "title");

  private final AnnouncementRepository announcementRepository;
  private final AnnouncementConverter announcementConverter;
  private final ActiveAnnouncementUtil activeAnnouncementUtil;
  private final AuditLogService auditLogService;
  private final CurrentAccountUtil currentAccountUtil;

  AdminAnnouncementServiceImpl(AnnouncementRepository announcementRepository,
      AnnouncementConverter announcementConverter, ActiveAnnouncementUtil activeAnnouncementUtil,
      AuditLogService auditLogService, CurrentAccountUtil currentAccountUtil) {
    this.announcementRepository = announcementRepository;
    this.announcementConverter = announcementConverter;
    this.activeAnnouncementUtil = activeAnnouncementUtil;
    this.auditLogService = auditLogService;
    this.currentAccountUtil = currentAccountUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AnnouncementResponseDto>> create(AnnouncementSaveDto saveDto) {
    if (endsBeforeStart(saveDto)) {
      return ResponseDto.badRequest(List.of("END_BEFORE_START"));
    }

    AnnouncementEntity announcement = this.announcementConverter.copyToAnnouncementEntity(saveDto,
        new AnnouncementEntity());
    announcement.setCreatedByAccountId(this.currentAccountUtil.get().getId());
    announcement = this.announcementRepository.save(announcement);
    this.auditLogService.record(AuditActionEnum.CREATE, AuditTargetEnum.ANNOUNCEMENT, announcement.getId(),
        announcement.getTitle(), null);
    TransactionUtil.runAfterCommit(this.activeAnnouncementUtil::evict);
    return ResponseDto.created(this.announcementConverter.toAnnouncementResponseDto(announcement));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AnnouncementResponseDto>> update(Long id, AnnouncementSaveDto saveDto) {
    AnnouncementEntity announcement = this.announcementRepository.findById(id).orElse(null);
    if (announcement == null) {
      return ResponseDto.notFound("Announcement not found");
    }
    if (endsBeforeStart(saveDto)) {
      return ResponseDto.badRequest(List.of("END_BEFORE_START"));
    }

    AuditChanges changes = changesOf(saveDto, announcement);
    this.announcementConverter.copyToAnnouncementEntity(saveDto, announcement);
    announcement = this.announcementRepository.save(announcement);
    this.auditLogService.recordUpdate(AuditTargetEnum.ANNOUNCEMENT, id, announcement.getTitle(), changes);
    TransactionUtil.runAfterCommit(this.activeAnnouncementUtil::evict);
    return ResponseDto.success(this.announcementConverter.toAnnouncementResponseDto(announcement));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    AnnouncementEntity announcement = this.announcementRepository.findById(id).orElse(null);
    if (announcement == null) {
      return ResponseDto.notFound("Announcement not found");
    }

    this.announcementRepository.delete(announcement);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.ANNOUNCEMENT, id, announcement.getTitle(),
        null);
    TransactionUtil.runAfterCommit(this.activeAnnouncementUtil::evict);
    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<AnnouncementResponseDto>>> find(AnnouncementFindDto query,
      Pageable pageable) {
    Specification<AnnouncementEntity> spec = (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      QueryUtil.addKeywordPredicate(root, criteriaBuilder, predicates, query.getKeyword(), "title", "content");
      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
    Page<AnnouncementEntity> page = this.announcementRepository.findAll(spec, QueryUtil.sortedBy(pageable, SORTABLE));
    return ResponseDto.success(ResponseSpecification.of(page,
        page.getContent().stream().map(this.announcementConverter::toAnnouncementResponseDto).toList()));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<AnnouncementResponseDto>> findById(Long id) {
    AnnouncementEntity announcement = this.announcementRepository.findById(id).orElse(null);
    if (announcement == null) {
      return ResponseDto.notFound("Announcement not found");
    }
    return ResponseDto.success(this.announcementConverter.toAnnouncementResponseDto(announcement));
  }

  private static boolean endsBeforeStart(AnnouncementSaveDto dto) {
    return dto.getEndsAt() != null && !dto.getEndsAt().isAfter(dto.getStartsAt());
  }

  // AuditChanges takes a missing value for one that stays, but here it removes the end
  private static AuditChanges changesOf(AnnouncementSaveDto dto, AnnouncementEntity announcement) {
    AuditChanges changes = AuditChanges.between(dto, announcement);
    if (dto.getEndsAt() != null || announcement.getEndsAt() == null) {
      return changes;
    }
    List<String> fields = new ArrayList<>(changes.fields());
    fields.add("endsAt");
    return new AuditChanges(fields, changes.isActive());
  }
}
