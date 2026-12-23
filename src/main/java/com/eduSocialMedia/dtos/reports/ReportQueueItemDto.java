package com.eduSocialMedia.dtos.reports;

import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.enums.ReportReasonEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;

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
public class ReportQueueItemDto {
  private ReportTargetEnum targetType;
  private Long targetId;
  // Null when the row is gone; a deleted target still has one
  private String targetLabel;
  // Null for a group without an owner, and for a group article written by an admin
  private UserBriefResponseDto owner;
  private long reportCount;
  private ReportReasonEnum topReason;
  private LocalDateTime firstReportedAt;
  private LocalDateTime lastReportedAt;
  private ReportStatusEnum status;
  private boolean targetExists;
}
