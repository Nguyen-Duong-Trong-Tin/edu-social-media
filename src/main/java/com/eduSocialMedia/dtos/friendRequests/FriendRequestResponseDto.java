package com.eduSocialMedia.dtos.friendRequests;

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
public class FriendRequestResponseDto {
  private Long id;
  // The other person: the sender of a received request, the receiver of a sent one
  private UserBriefResponseDto user;
  private Long mutualFriendCount;
  private LocalDateTime createdAt;
}
