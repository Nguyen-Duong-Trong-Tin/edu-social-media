package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class MeetingChatLimitUtilTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingChatLimitUtil limit = new MeetingChatLimitUtil();

  @Test
  void allowsTenMessagesInAnyTenSeconds() {
    for (int second = 0; second < 10; second++) {
      assertThat(limit.tryAcquire(7L, NOW.plusSeconds(second))).isTrue();
    }
    assertThat(limit.tryAcquire(7L, NOW.plusSeconds(9))).isFalse();
    assertThat(limit.tryAcquire(8L, NOW.plusSeconds(9))).isTrue();
    // Only the first message has left the window
    assertThat(limit.tryAcquire(7L, NOW.plusSeconds(10))).isTrue();
    assertThat(limit.tryAcquire(7L, NOW.plusSeconds(10))).isFalse();
  }
}
