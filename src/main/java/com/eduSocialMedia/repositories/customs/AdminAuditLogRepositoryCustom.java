package com.eduSocialMedia.repositories.customs;

import org.springframework.data.jpa.domain.Specification;

import com.eduSocialMedia.dtos.auditLogs.AuditLogFindDto;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;

public interface AdminAuditLogRepositoryCustom {
  Specification<AdminAuditLogEntity> hasCriteria(AuditLogFindDto query);
}
