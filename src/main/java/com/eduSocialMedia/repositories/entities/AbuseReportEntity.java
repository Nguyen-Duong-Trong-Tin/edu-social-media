package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.ReportActionEnum;
import com.eduSocialMedia.enums.ReportReasonEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * One user reporting something. A user has at most one open report about the same target. Never tell users who
 * reported them: only the admin API may return the reporter.
 */
@Entity
@Table(name = "abuse_reports")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AbuseReportEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reporter_id", nullable = false)
  private UserEntity reporter;

  @Enumerated(EnumType.STRING)
  @Column(name = "target_type", nullable = false, length = 30)
  private ReportTargetEnum targetType;

  @Column(name = "target_id", nullable = false)
  private Long targetId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ReportReasonEnum reason;

  @Column(length = 500)
  private String note;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  @Builder.Default
  private ReportStatusEnum status = ReportStatusEnum.OPEN;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private ReportActionEnum resolution;

  @Column(name = "handled_by_account_id")
  private Long handledByAccountId;

  @Column(name = "handled_at")
  private LocalDateTime handledAt;

  public void handle(ReportActionEnum action, Long accountId, LocalDateTime now) {
    this.status = action == ReportActionEnum.DISMISS ? ReportStatusEnum.DISMISSED : ReportStatusEnum.RESOLVED;
    this.resolution = action;
    this.handledByAccountId = accountId;
    this.handledAt = now;
  }
}
