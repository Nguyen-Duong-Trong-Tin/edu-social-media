package com.eduSocialMedia.services;

import java.util.Map;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Builds the JSON metadata of LiveKit rooms and participants. Only the backend writes it, the frontend reads it.
 */
public interface MeetingRoomStateService {
  String buildRoomMetadata(MeetingEntity meeting, MeetingSessionEntity session);

  /**
   * Sends the current metadata to the running room. Does nothing when the meeting is not live.
   */
  void pushRoomMetadata(MeetingEntity meeting);

  /**
   * handRaisedAt is in epoch milliseconds, null when the hand is down.
   */
  String buildParticipantMetadata(UserEntity user, MeetingRoleEnum role, Long handRaisedAt);

  /**
   * An empty map when the JSON is missing or invalid.
   */
  Map<String, Object> parseParticipantMetadata(String json);
}
