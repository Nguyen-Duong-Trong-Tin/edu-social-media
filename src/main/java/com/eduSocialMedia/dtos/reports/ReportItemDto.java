package com.eduSocialMedia.dtos.reports;

import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.enums.ReportActionEnum;
import com.eduSocialMedia.enums.ReportReasonEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;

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
public class ReportItemDto {
  private Long id;
  private UserBriefResponseDto reporter;
  private ReportReasonEnum reason;
  private String note;
  private ReportStatusEnum status;
  private ReportActionEnum resolution;
  private String handledByName;
  private LocalDateTime handledAt;
  private LocalDateTime createdAt;
}
