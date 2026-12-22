package com.eduSocialMedia.utils;

import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Lets a user vote, ask and upvote at most 20 times in any 10 seconds: the whole room is told every time.
 */
@Component
public class MeetingActivityLimitUtil extends SlidingWindowLimiter {
  public MeetingActivityLimitUtil() {
    super(20, Duration.ofSeconds(10));
  }
}
