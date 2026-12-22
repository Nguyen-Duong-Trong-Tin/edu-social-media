package com.eduSocialMedia.contants;

/**
 * Codes the meeting APIs return as the first item of "errors".
 */
public final class MeetingErrorCode {
  public static final String ASK_TO_JOIN = "ASK_TO_JOIN";
  public static final String WAIT_FOR_HOST = "WAIT_FOR_HOST";
  public static final String ACCESS_DENIED = "ACCESS_DENIED";
  public static final String MEETING_NOT_LIVE = "MEETING_NOT_LIVE";
  public static final String TOO_MANY_REQUESTS = "TOO_MANY_REQUESTS";
  public static final String PARTICIPANT_NOT_IN_ROOM = "PARTICIPANT_NOT_IN_ROOM";
  public static final String NOT_IN_MEETING = "NOT_IN_MEETING";
  public static final String CHAT_DISABLED = "CHAT_DISABLED";
  public static final String ALREADY_RECORDING = "ALREADY_RECORDING";
  public static final String NOT_RECORDING = "NOT_RECORDING";
  public static final String RECORDING_NOT_READY = "RECORDING_NOT_READY";
  public static final String TRANSCRIPT_NOT_ACTIVE = "TRANSCRIPT_NOT_ACTIVE";
  public static final String POLL_CLOSED = "POLL_CLOSED";
  public static final String BREAKOUTS_ALREADY_OPEN = "BREAKOUTS_ALREADY_OPEN";
  public static final String BREAKOUT_CLOSING = "BREAKOUT_CLOSING";
  public static final String GUESTS_NOT_ALLOWED = "GUESTS_NOT_ALLOWED";
  public static final String NOT_ASSIGNED = "NOT_ASSIGNED";
  public static final String AI_NOT_CONFIGURED = "AI_NOT_CONFIGURED";
  public static final String SESSION_NOT_ENDED = "SESSION_NOT_ENDED";
  public static final String NOT_HOST = "NOT_HOST";
  public static final String NOT_GROUP_MANAGER = "NOT_GROUP_MANAGER";

  private MeetingErrorCode() {
  }
}
