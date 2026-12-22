package com.eduSocialMedia.utils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Lets a user send at most 10 chat messages in any 10 seconds (kept per app instance, cleared on restart).
 */
@Component
public class MeetingChatLimitUtil {
  private static final int MAX_MESSAGES = 10;
  private static final Duration WINDOW = Duration.ofSeconds(10);
  // Past this many tracked users, those who stopped writing are purged
  private static final int CLEANUP_THRESHOLD = 1_000;

  // The times are oldest first, and the lists are never modified
  private final Map<Long, List<LocalDateTime>> sentAt = new ConcurrentHashMap<>();

  /**
   * False when the user has to wait. Refused attempts do not extend the wait.
   */
  public boolean tryAcquire(Long userId, LocalDateTime now) {
    LocalDateTime oldest = now.minus(WINDOW);
    if (this.sentAt.size() > CLEANUP_THRESHOLD) {
      this.sentAt.values().removeIf(times -> !times.getLast().isAfter(oldest));
    }

    boolean[] acquired = { false };
    this.sentAt.compute(userId, (key, times) -> {
      List<LocalDateTime> recent = new ArrayList<>(
          times == null ? List.of() : times.stream().filter(time -> time.isAfter(oldest)).toList());
      acquired[0] = recent.size() < MAX_MESSAGES;
      if (acquired[0]) {
        recent.add(now);
      }
      return recent;
    });
    return acquired[0];
  }
}
