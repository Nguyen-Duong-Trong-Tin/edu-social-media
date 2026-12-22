package com.eduSocialMedia.utils;

import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Lets a user send transcript segments at most 10 times in any 20 seconds. Browsers send them every 5 seconds.
 */
@Component
public class MeetingTranscriptLimitUtil extends SlidingWindowLimiter {
  public MeetingTranscriptLimitUtil() {
    super(10, Duration.ofSeconds(20));
  }
}
