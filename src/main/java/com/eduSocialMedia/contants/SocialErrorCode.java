package com.eduSocialMedia.contants;

/**
 * Codes the friend and block APIs return as the first item of "errors".
 */
public final class SocialErrorCode {
  public static final String CANNOT_FRIEND_SELF = "CANNOT_FRIEND_SELF";
  public static final String CANNOT_BLOCK_SELF = "CANNOT_BLOCK_SELF";
  public static final String BLOCKED = "BLOCKED";
  public static final String NOT_REQUEST_RECEIVER = "NOT_REQUEST_RECEIVER";
  public static final String NOT_REQUEST_SENDER = "NOT_REQUEST_SENDER";
  public static final String ALREADY_FRIENDS = "ALREADY_FRIENDS";
  public static final String REQUEST_ALREADY_SENT = "REQUEST_ALREADY_SENT";
  public static final String REQUEST_NOT_PENDING = "REQUEST_NOT_PENDING";
  public static final String REQUEST_COOLDOWN = "REQUEST_COOLDOWN";
  public static final String NOT_FRIENDS = "NOT_FRIENDS";
  public static final String FRIEND_LIMIT_REACHED = "FRIEND_LIMIT_REACHED";
  public static final String TOO_MANY_REQUESTS = "TOO_MANY_REQUESTS";

  private SocialErrorCode() {
  }
}
