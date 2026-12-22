package com.eduSocialMedia.services;

import java.util.Map;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

import livekit.LivekitModels.ParticipantInfo;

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
   * For somebody without an account.
   */
  String buildGuestMetadata(String displayName);

  /**
   * Like buildRoomMetadata, for a breakout room: nothing is recorded or written down there.
   */
  String buildBreakoutMetadata(MeetingEntity meeting, MeetingSessionEntity session, Long breakoutId);

  String buildBreakoutParticipantMetadata(UserEntity user, MeetingRoleEnum role, Long breakoutId);

  /**
   * An empty map when the JSON is missing or invalid.
   */
  Map<String, Object> parseParticipantMetadata(String json);

  /**
   * PARTICIPANT when the metadata does not tell.
   */
  MeetingRoleEnum roleOf(ParticipantInfo participant);

  /**
   * Changes the role in the metadata of a connected participant and keeps the rest.
   */
  void updateRole(String roomName, ParticipantInfo participant, MeetingRoleEnum role);

  /**
   * Raises or lowers the hand of a connected participant. A raised hand keeps the time it was first raised.
   */
  void updateHand(String roomName, ParticipantInfo participant, boolean raised);
}
