package com.eduSocialMedia.utils;

import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Lets a user send at most 30 friend requests in any hour.
 */
@Component
public class FriendRequestLimitUtil extends SlidingWindowLimiter {
  public FriendRequestLimitUtil() {
    super(30, Duration.ofHours(1));
  }
}
