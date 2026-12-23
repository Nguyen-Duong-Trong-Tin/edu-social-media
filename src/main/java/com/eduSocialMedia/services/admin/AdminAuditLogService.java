package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auditLogs.AuditLogFindDto;
import com.eduSocialMedia.dtos.auditLogs.AuditLogResponseDto;

public interface AdminAuditLogService {
  /**
   * Newest first, whatever order the caller asks for.
   */
  ResponseEntity<ResponseDto<ResponseSpecification<AuditLogResponseDto>>> find(AuditLogFindDto query,
      Pageable pageable);
}
