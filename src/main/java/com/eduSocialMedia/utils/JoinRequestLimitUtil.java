package com.eduSocialMedia.utils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Lets a user ask to join a session once every 10 seconds (kept per app instance, cleared on restart). Not based on
 * the stored request, because canceling deletes it.
 */
@Component
public class JoinRequestLimitUtil {
  private static final Duration INTERVAL = Duration.ofSeconds(10);
  // Past this many tracked keys, expired ones are purged
  private static final int CLEANUP_THRESHOLD = 1_000;

  private final Map<Key, LocalDateTime> lastRequests = new ConcurrentHashMap<>();

  private record Key(Long sessionId, Long userId) {
  }

  /**
   * False when the user asked less than 10 seconds ago. Refused attempts do not extend the wait.
   */
  public boolean tryAcquire(Long sessionId, Long userId, LocalDateTime now) {
    LocalDateTime oldest = now.minus(INTERVAL);
    if (this.lastRequests.size() > CLEANUP_THRESHOLD) {
      this.lastRequests.values().removeIf(last -> !last.isAfter(oldest));
    }

    boolean[] acquired = { false };
    this.lastRequests.compute(new Key(sessionId, userId), (key, last) -> {
      acquired[0] = last == null || !last.isAfter(oldest);
      return acquired[0] ? now : last;
    });
    return acquired[0];
  }
}
