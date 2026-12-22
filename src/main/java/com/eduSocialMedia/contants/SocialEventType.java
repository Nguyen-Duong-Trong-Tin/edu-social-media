package com.eduSocialMedia.contants;

/**
 * Types of the events sent to /user/queue/social.
 */
public final class SocialEventType {
  public static final String FRIEND_REQUEST_RECEIVED = "FRIEND_REQUEST_RECEIVED";
  public static final String FRIEND_REQUEST_CANCELED = "FRIEND_REQUEST_CANCELED";
  public static final String FRIEND_REQUEST_ACCEPTED = "FRIEND_REQUEST_ACCEPTED";

  private SocialEventType() {
  }
}
