package com.eduSocialMedia.utils;

import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Lets a user send at most 10 chat messages in any 10 seconds.
 */
@Component
public class MeetingChatLimitUtil extends SlidingWindowLimiter {
  public MeetingChatLimitUtil() {
    super(10, Duration.ofSeconds(10));
  }
}
