package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class GuestRequestLimitUtilTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  @Test
  void allowsFiveRequestsPerAddressInTenMinutes() {
    GuestRequestLimitUtil limit = new GuestRequestLimitUtil();
    for (int i = 0; i < 5; i++) {
      assertThat(limit.tryAcquire("1.1.1.1", NOW.plusMinutes(i))).isTrue();
    }
    assertThat(limit.tryAcquire("1.1.1.1", NOW.plusMinutes(9))).isFalse();
    assertThat(limit.tryAcquire("2.2.2.2", NOW.plusMinutes(9))).isTrue();
    assertThat(limit.tryAcquire("1.1.1.1", NOW.plusMinutes(10))).isTrue();
  }
}
