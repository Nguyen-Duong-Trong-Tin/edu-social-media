package com.eduSocialMedia.services;

import java.util.Collection;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

import livekit.LivekitModels.ParticipantInfo;

/**
 * Applies the decisions of the hosts to a running LiveKit room. Checks no permission: callers do.
 * Publish sources use LiveKit's names, see LiveKitService.
 */
public interface MeetingRoomControlService {
  /**
   * Mutes the tracks of these sources that are on.
   */
  void muteTracks(String roomName, ParticipantInfo participant, Collection<String> sources);

  /**
   * Mutes the microphone of everyone without host rights.
   */
  void muteAllParticipants(String roomName);

  /**
   * Gives the participant the role: metadata and what they may publish.
   */
  void applyRole(MeetingEntity meeting, String roomName, ParticipantInfo participant, MeetingRoleEnum role);

  /**
   * Makes everyone without host rights follow the meeting's allow* settings, and mutes what is no longer allowed.
   */
  void applyPublishSettings(MeetingEntity meeting, String roomName);
}
