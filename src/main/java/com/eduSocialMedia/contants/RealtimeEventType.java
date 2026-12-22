package com.eduSocialMedia.contants;

/**
 * Values of "type" in the events sent to /user/queue/meetings.
 */
public final class RealtimeEventType {
  public static final String MEETING_STARTED = "MEETING_STARTED";
  public static final String MEETING_ENDED = "MEETING_ENDED";
  public static final String JOIN_REQUEST_CREATED = "JOIN_REQUEST_CREATED";
  public static final String JOIN_REQUEST_CANCELED = "JOIN_REQUEST_CANCELED";
  public static final String JOIN_REQUEST_RESOLVED = "JOIN_REQUEST_RESOLVED";
  public static final String JOIN_REQUEST_APPROVED = "JOIN_REQUEST_APPROVED";
  public static final String JOIN_REQUEST_DENIED = "JOIN_REQUEST_DENIED";
  public static final String MEETING_INVITED = "MEETING_INVITED";
  public static final String MEETING_REMINDER = "MEETING_REMINDER";
  public static final String RING = "RING";
  public static final String RING_CANCELED = "RING_CANCELED";
  public static final String RING_DECLINED = "RING_DECLINED";
  public static final String RECORDING_READY = "RECORDING_READY";
  public static final String NOTES_READY = "NOTES_READY";
  public static final String BREAKOUT_ASSIGNED = "BREAKOUT_ASSIGNED";
  public static final String BREAKOUT_CLOSED = "BREAKOUT_CLOSED";
  public static final String BREAKOUT_HELP_REQUESTED = "BREAKOUT_HELP_REQUESTED";

  private RealtimeEventType() {
  }
}
