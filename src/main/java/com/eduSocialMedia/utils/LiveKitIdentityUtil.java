package com.eduSocialMedia.utils;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Maps users ("user-{userId}") and guests ("guest-{guestRequestId}") to LiveKit participant identities and back.
 */
public final class LiveKitIdentityUtil {
  private static final String USER_PREFIX = "user-";
  private static final String GUEST_PREFIX = "guest-";
  // Only the form identityOf produces: no sign, no leading zero
  private static final Pattern USER_IDENTITY = Pattern.compile("user-(0|[1-9][0-9]*)");
  private static final Pattern GUEST_IDENTITY = Pattern.compile("guest-(0|[1-9][0-9]*)");

  private LiveKitIdentityUtil() {
  }

  public static String identityOf(Long userId) {
    Objects.requireNonNull(userId, "userId");
    return USER_PREFIX + userId;
  }

  public static String identityOfGuest(Long guestRequestId) {
    Objects.requireNonNull(guestRequestId, "guestRequestId");
    return GUEST_PREFIX + guestRequestId;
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
    return idOf(identity, USER_IDENTITY, USER_PREFIX);
  }

  /**
   * The guest request id inside a "guest-{guestRequestId}" identity, or null for anything else.
   */
  public static Long guestRequestIdOf(String identity) {
    return idOf(identity, GUEST_IDENTITY, GUEST_PREFIX);
  }

  private static Long idOf(String identity, Pattern pattern, String prefix) {
    if (identity == null || !pattern.matcher(identity).matches()) {
      return null;
    }
    try {
      return Long.valueOf(identity.substring(prefix.length()));
    } catch (NumberFormatException ex) {
      // Too many digits for a Long
      return null;
    }
  }
}
