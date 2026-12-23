package com.eduSocialMedia.dtos.reports;

import com.eduSocialMedia.enums.ReportReasonEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
public class ReportCreateDto {
  @NotNull(message = "Target type is not null")
  private ReportTargetEnum targetType;

  @NotNull(message = "Target id is not null")
  private Long targetId;

  @NotNull(message = "Reason is not null")
  private ReportReasonEnum reason;

  @Size(max = 500, message = "Note maximum length is 500 characters")
  private String note;
}
