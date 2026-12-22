package com.eduSocialMedia.dtos.meetings;

import jakarta.validation.constraints.NotNull;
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
public class MeetingCaptionsDto {
  @NotNull(message = "Enabled is required")
  private Boolean enabled;
}
