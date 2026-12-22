package com.eduSocialMedia.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LiveKitIdentityUtilTest {
  @Test
  void identityOfPrefixesUserId() {
    assertEquals("user-7", LiveKitIdentityUtil.identityOf(7L));
  }

  @Test
  void identityOfRejectsNull() {
    assertThrows(NullPointerException.class, () -> LiveKitIdentityUtil.identityOf(null));
  }

  @ParameterizedTest
  @ValueSource(longs = { 0L, 1L, 7L, 123456789L, Long.MAX_VALUE })
  void userIdOfReadsBackIdentityOf(long userId) {
    assertEquals(userId, LiveKitIdentityUtil.userIdOf(LiveKitIdentityUtil.identityOf(userId)));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {
      "user-", "user-abc", "user-7x", "user--7", "user-+7", "user-007", "user- 7", " user-7", "USER-7",
      "guest-5", "EG_abc123", "7", "user-9223372036854775808" })
  void userIdOfReturnsNullForOtherIdentities(String identity) {
    assertNull(LiveKitIdentityUtil.userIdOf(identity));
  }
}
