package com.eduSocialMedia.dtos.users;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AdminUserResponseDto extends UserResponseDto {
  private Long friendCount;
  private String lockedReason;
  private LocalDateTime lockedAt;
  private LocalDateTime lockedUntil;
  // Only in the details of one user
  private String lockedByName;
}
