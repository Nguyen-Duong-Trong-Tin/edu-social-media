package com.eduSocialMedia.services;

import com.eduSocialMedia.repositories.entities.MeetingEntity;

public interface MeetingDeletionService {
  /**
   * Ends the call if there is one, deletes the meeting and mails the people invited to it.
   * It calls LiveKit, so do not call it inside a transaction.
   */
  void delete(MeetingEntity meeting);
}
