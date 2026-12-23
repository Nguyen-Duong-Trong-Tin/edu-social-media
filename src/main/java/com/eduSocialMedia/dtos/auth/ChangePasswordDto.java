package com.eduSocialMedia.dtos.auth;

import jakarta.validation.constraints.NotBlank;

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
public class ChangePasswordDto {
  @NotBlank(message = "Current password is not blank")
  private String currentPassword;

  @NotBlank(message = "New password is not blank")
  private String newPassword;
}
