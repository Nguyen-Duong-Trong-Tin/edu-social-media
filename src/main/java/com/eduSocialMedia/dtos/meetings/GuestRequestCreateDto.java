package com.eduSocialMedia.dtos.meetings;

import jakarta.validation.constraints.NotBlank;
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
public class GuestRequestCreateDto {
  // 2 to 50 characters once trimmed, checked by the service
  @NotBlank(message = "Display name is required")
  @Size(max = 200, message = "Display name is too long")
  private String displayName;
}
