package com.eduSocialMedia.dtos.auditLogs;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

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
public class AuditLogFindDto {
  private Long accountId;
  private AuditActionEnum action;
  private AuditTargetEnum targetType;
  private Long targetId;

  // Days, both included
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate from;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate to;
}
