package com.eduSocialMedia.services;

import java.time.LocalDateTime;

import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

public interface MeetingSessionLifecycleService {
  /**
   * Ends the session, closes its open attendances and publishes MeetingSessionEndedEvent.
   * Does nothing when the session already ended, also when two callers end it at the same time.
   */
  void endSession(MeetingSessionEntity session, LocalDateTime endedAt);

  /**
   * Disconnects everyone from the running session and ends it. Returns false when the meeting is not live.
   * It calls LiveKit, so do not call it inside a transaction.
   */
  boolean endActiveSession(MeetingEntity meeting);

  /**
   * Closes attendances left open in ended sessions, e.g. when a "joined" webhook arrived after the end.
   */
  void closeLeftoverAttendances();
}
