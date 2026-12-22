package com.eduSocialMedia.services;

import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

/**
 * Makes the AI notes of meeting sessions, in the background.
 */
public interface MeetingNotesService {
  /**
   * Makes the notes of an ended session, if it has any waiting, once the last words of the transcript are in.
   */
  void schedule(MeetingSessionEntity session);

  /**
   * Takes care of notes that were forgotten when the server stopped, or that wait for a recording to be finished.
   */
  void resumeUnfinished();
}
