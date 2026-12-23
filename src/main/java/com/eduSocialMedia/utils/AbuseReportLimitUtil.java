package com.eduSocialMedia.utils;

import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Lets a user report at most 20 things in any hour.
 */
@Component
public class AbuseReportLimitUtil extends SlidingWindowLimiter {
  public AbuseReportLimitUtil() {
    super(20, Duration.ofHours(1));
  }
}
