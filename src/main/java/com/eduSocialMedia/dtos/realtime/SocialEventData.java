package com.eduSocialMedia.dtos.realtime;

import com.eduSocialMedia.dtos.friendRequests.FriendRequestResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;

/**
 * What "data" holds for each type of social event.
 */
public final class SocialEventData {
  private SocialEventData() {
  }

  public record FriendRequestReceived(FriendRequestResponseDto request) {
  }

  public record FriendRequestCanceled(Long requestId, Long userId) {
  }

  public record FriendRequestAccepted(UserBriefResponseDto user, Long mutualFriendCount) {
  }
}
