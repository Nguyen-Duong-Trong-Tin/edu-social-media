package com.eduSocialMedia.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.eduSocialMedia.repositories.customs.AdminAuditLogRepositoryCustom;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLogEntity, Long>,
    JpaSpecificationExecutor<AdminAuditLogEntity>, AdminAuditLogRepositoryCustom {
}
