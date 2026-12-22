package com.eduSocialMedia.dtos.friends;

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
public class FriendResponseDto {
  private UserBriefResponseDto user;
  private Long mutualFriendCount;
  private LocalDateTime friendsSince;
}
