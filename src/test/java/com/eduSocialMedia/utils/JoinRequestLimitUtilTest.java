package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class JoinRequestLimitUtilTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final JoinRequestLimitUtil limit = new JoinRequestLimitUtil();

  @Test
  void allowsOneRequestEveryTenSecondsPerUserAndSession() {
    assertThat(limit.tryAcquire(44L, 9L, NOW)).isTrue();
    assertThat(limit.tryAcquire(44L, 9L, NOW.plusSeconds(9))).isFalse();
    assertThat(limit.tryAcquire(44L, 8L, NOW.plusSeconds(9))).isTrue();
    assertThat(limit.tryAcquire(45L, 9L, NOW.plusSeconds(9))).isTrue();
    // The refused attempt at +9s did not restart the wait
    assertThat(limit.tryAcquire(44L, 9L, NOW.plusSeconds(10))).isTrue();
  }

  @Test
  void purgingKeepsTheRequestsThatStillCount() {
    for (long userId = 0; userId < 1_100; userId++) {
      limit.tryAcquire(1L, userId, NOW);
    }
    limit.tryAcquire(44L, 9L, NOW.plusSeconds(8));

    assertThat(limit.tryAcquire(44L, 10L, NOW.plusSeconds(12))).isTrue();
    assertThat(limit.tryAcquire(44L, 9L, NOW.plusSeconds(12))).isFalse();
  }
}
