package com.eduSocialMedia.dtos.blocks;

import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.users.UserBriefResponseDto;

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
public class BlockedUserResponseDto {
  private UserBriefResponseDto user;
  private LocalDateTime blockedAt;
}
