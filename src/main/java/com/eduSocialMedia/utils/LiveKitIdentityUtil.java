package com.eduSocialMedia.utils;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Maps users to LiveKit participant identities ("user-{userId}") and back.
 */
public final class LiveKitIdentityUtil {
  private static final String USER_PREFIX = "user-";
  private static final String GUEST_PREFIX = "guest-";
  // Only the form identityOf produces: no sign, no leading zero
  private static final Pattern USER_IDENTITY = Pattern.compile("user-(0|[1-9][0-9]*)");

  private LiveKitIdentityUtil() {
  }

  public static String identityOf(Long userId) {
    Objects.requireNonNull(userId, "userId");
    return USER_PREFIX + userId;
  }

  /**
   * True for people (users and guests), false for other participants such as the egress recorder.
   */
  public static boolean isPerson(String identity) {
    return identity != null && (identity.startsWith(USER_PREFIX) || identity.startsWith(GUEST_PREFIX));
  }

  /**
   * The user id inside a "user-{userId}" identity, or null for anything else (guests, egress, malformed values).
   */
  public static Long userIdOf(String identity) {
    if (identity == null || !USER_IDENTITY.matcher(identity).matches()) {
      return null;
    }
    try {
      return Long.valueOf(identity.substring(USER_PREFIX.length()));
    } catch (NumberFormatException ex) {
      // Too many digits for a Long
      return null;
    }
  }
}
