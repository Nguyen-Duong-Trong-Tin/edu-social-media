package com.eduSocialMedia.services;

import java.util.Collection;

import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Tells people about a meeting by mail and in the app. Needs the host of the meeting to be loaded. Inside a
 * transaction everything leaves once it commits.
 */
public interface MeetingNotificationService {
  /**
   * @param emailsWithoutAccount people who first have to register
   */
  void sendInvitations(MeetingEntity meeting, Collection<UserEntity> users, Collection<String> emailsWithoutAccount,
      UserEntity invitedBy);

  /**
   * Mails the new title or schedule to co-hosts and invitees. Nothing for a meeting without a schedule or over.
   */
  void sendUpdate(MeetingEntity meeting);

  /**
   * Mails co-hosts and invitees that the meeting is off, under the same conditions as sendUpdate.
   */
  void sendCancellation(MeetingEntity meeting);

  /**
   * Reminds everyone concerned, at most once per scheduled start.
   */
  void sendReminder(MeetingEntity meeting);
}
