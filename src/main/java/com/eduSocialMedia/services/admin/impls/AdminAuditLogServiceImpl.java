package com.eduSocialMedia.services.admin.impls;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.AuditLogConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auditLogs.AuditLogFindDto;
import com.eduSocialMedia.dtos.auditLogs.AuditLogResponseDto;
import com.eduSocialMedia.repositories.AdminAuditLogRepository;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.services.admin.AdminAuditLogService;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class AdminAuditLogServiceImpl implements AdminAuditLogService {
  private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

  private final AdminAuditLogRepository auditLogRepository;
  private final AuditLogConverter auditLogConverter;

  AdminAuditLogServiceImpl(AdminAuditLogRepository auditLogRepository, AuditLogConverter auditLogConverter) {
    this.auditLogRepository = auditLogRepository;
    this.auditLogConverter = auditLogConverter;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<AuditLogResponseDto>>> find(AuditLogFindDto query,
      Pageable pageable) {
    Page<AdminAuditLogEntity> page = this.auditLogRepository.findAll(this.auditLogRepository.hasCriteria(query),
        QueryUtil.sorted(pageable, NEWEST_FIRST));
    return ResponseDto.success(ResponseSpecification.of(page,
        page.getContent().stream().map(this.auditLogConverter::toAuditLogResponseDto).toList()));
  }
}
