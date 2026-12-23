package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auditLogs.AuditLogFindDto;
import com.eduSocialMedia.dtos.auditLogs.AuditLogResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminAuditLogService;

@RestController
@RequestMapping("/v1/admin/audit-logs")
public class AdminAuditLogController {
  private final AdminAuditLogService auditLogService;

  AdminAuditLogController(AdminAuditLogService auditLogService) {
    this.auditLogService = auditLogService;
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_AUDIT_LOGS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AuditLogResponseDto>>> find(AuditLogFindDto query,
      Pageable pageable) {
    return this.auditLogService.find(query, pageable);
  }
}
