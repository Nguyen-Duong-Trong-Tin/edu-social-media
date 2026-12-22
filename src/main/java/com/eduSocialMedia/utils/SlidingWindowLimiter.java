package com.eduSocialMedia.utils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lets a user do something a limited number of times in any window of time (kept per app instance, cleared on
 * restart).
 */
public abstract class SlidingWindowLimiter {
  // Past this many tracked users, those who stopped are purged
  private static final int CLEANUP_THRESHOLD = 1_000;

  private final int maxAttempts;
  private final Duration window;

  // The times are oldest first, and the lists are never modified
  private final Map<Long, List<LocalDateTime>> acquiredAt = new ConcurrentHashMap<>();

  protected SlidingWindowLimiter(int maxAttempts, Duration window) {
    this.maxAttempts = maxAttempts;
    this.window = window;
  }

  /**
   * False when the user has to wait. Refused attempts do not extend the wait.
   */
  public boolean tryAcquire(Long userId, LocalDateTime now) {
    LocalDateTime oldest = now.minus(this.window);
    if (this.acquiredAt.size() > CLEANUP_THRESHOLD) {
      this.acquiredAt.values().removeIf(times -> !times.getLast().isAfter(oldest));
    }

    boolean[] acquired = { false };
    this.acquiredAt.compute(userId, (key, times) -> {
      List<LocalDateTime> recent = new ArrayList<>(
          times == null ? List.of() : times.stream().filter(time -> time.isAfter(oldest)).toList());
      acquired[0] = recent.size() < this.maxAttempts;
      if (acquired[0]) {
        recent.add(now);
      }
      return recent;
    });
    return acquired[0];
  }
}
