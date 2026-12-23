package com.eduSocialMedia.dtos.auth;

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
public class TemporaryPasswordResponseDto {
  // Shown once: it is not stored anywhere
  private String temporaryPassword;
}
