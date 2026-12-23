package com.eduSocialMedia.repositories.entities;

import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * What an admin did. Rows are only added, never changed or deleted.
 */
@Entity
@Table(name = "admin_audit_logs")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AdminAuditLogEntity extends BaseEntity {
  // Null: done by the system
  @Column(name = "account_id")
  private Long accountId;

  // As it was at the time
  @Column(name = "account_name", nullable = false, length = 100)
  private String accountName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 50)
  private AuditActionEnum action;

  @Enumerated(EnumType.STRING)
  @Column(name = "target_type", nullable = false, length = 30)
  private AuditTargetEnum targetType;

  @Column(name = "target_id")
  private Long targetId;

  @Column(name = "target_label")
  private String targetLabel;

  @Column(columnDefinition = "TEXT")
  private String detail;

  @Column(length = 64)
  private String ip;
}
