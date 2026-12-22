package com.eduSocialMedia.utils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Lets an IP address send 5 guest requests within 10 minutes (kept per app instance, cleared on restart).
 */
@Component
public class GuestRequestLimitUtil {
  private static final int MAX_REQUESTS = 5;
  private static final Duration WINDOW = Duration.ofMinutes(10);
  // Past this many tracked addresses, expired ones are purged
  private static final int CLEANUP_THRESHOLD = 1_000;

  private final Map<String, Requests> requests = new ConcurrentHashMap<>();

  private record Requests(int count, LocalDateTime windowStart) {
  }

  public boolean tryAcquire(String ip, LocalDateTime now) {
    LocalDateTime oldest = now.minus(WINDOW);
    if (this.requests.size() > CLEANUP_THRESHOLD) {
      this.requests.values().removeIf(old -> !old.windowStart().isAfter(oldest));
    }
    return this.requests.compute(ip, (key, old) -> old == null || !old.windowStart().isAfter(oldest)
        ? new Requests(1, now)
        // Stops counting there, so the number cannot overflow
        : new Requests(Math.min(old.count() + 1, MAX_REQUESTS + 1), old.windowStart())).count() <= MAX_REQUESTS;
  }
}
