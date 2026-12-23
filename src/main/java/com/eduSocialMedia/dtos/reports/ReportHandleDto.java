package com.eduSocialMedia.dtos.reports;

import com.eduSocialMedia.enums.ReportActionEnum;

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
public class ReportHandleDto {
  @NotNull(message = "Action is not null")
  private ReportActionEnum action;

  // For LOCK_USER: 1, 7 or 30. Null: until an admin unlocks the user
  private Integer lockDays;

  // Kept in the audit log. For LOCK_USER it is also the reason, which the user is shown at login
  @Size(max = 500, message = "Note maximum length is 500 characters")
  private String note;
}
