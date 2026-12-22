package com.eduSocialMedia.services;

import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

/**
 * Closes breakout rooms: when a host asks, when their time is up and when their session ends.
 */
public interface MeetingBreakoutService {
  /**
   * Tells everyone to go back to the main room, and deletes the breakout rooms a minute later. False when there is
   * none to close.
   */
  boolean close(MeetingEntity meeting, MeetingSessionEntity session);

  /**
   * Deletes the breakout rooms of an ended session at once.
   */
  void deleteAll(Long sessionId);

  /**
   * Closes the rooms whose time is up and deletes those that have been closing long enough. Also ends sessions
   * everybody has left from a breakout room.
   */
  void closeDue();
}
