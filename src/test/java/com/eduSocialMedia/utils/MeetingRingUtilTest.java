package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

class MeetingRingUtilTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRingUtil rings = new MeetingRingUtil();

  @Test
  void ringsOnceUntilStoppedOrExpired() {
    assertThat(start(8L, 1L, NOW)).isTrue();
    assertThat(start(8L, 2L, NOW.plusSeconds(44))).isFalse();
    assertThat(start(8L, 2L, NOW.plusSeconds(45))).isTrue();

    assertThat(rings.stop(12L, 8L, NOW.plusSeconds(50)).orElseThrow().callerId()).isEqualTo(2L);
    assertThat(rings.stop(12L, 8L, NOW.plusSeconds(50))).isEmpty();
  }

  @Test
  void anExpiredRingCannotBeAnswered() {
    start(8L, 1L, NOW);
    assertThat(rings.stop(12L, 8L, NOW.plusSeconds(45))).isEmpty();
  }

  @Test
  void callersCancelOnlyTheirOwnRings() {
    start(7L, 1L, NOW);
    start(8L, 1L, NOW);
    start(9L, 2L, NOW);

    assertThat(rings.cancel(12L, 1L, List.of(8L, 9L), NOW)).containsExactly(8L);
    assertThat(rings.cancel(99L, 1L, null, NOW)).isEmpty();
    assertThat(rings.cancel(12L, 1L, null, NOW)).containsExactly(7L);
    assertThat(rings.stop(12L, 9L, NOW)).isPresent();
  }

  private boolean start(Long calleeId, Long callerId, LocalDateTime now) {
    return rings.start(12L, "abc-defg-hij", calleeId, callerId, now);
  }
}
