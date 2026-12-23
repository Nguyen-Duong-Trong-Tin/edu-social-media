package com.eduSocialMedia.dtos.auditLogs;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AuditLogResponseDto {
  private Long id;
  // Null: done by the system
  private Long accountId;
  private String accountName;
  private AuditActionEnum action;
  private AuditTargetEnum targetType;
  private Long targetId;
  private String targetLabel;
  private String detail;
  private String ip;
  private LocalDateTime createdAt;
}
