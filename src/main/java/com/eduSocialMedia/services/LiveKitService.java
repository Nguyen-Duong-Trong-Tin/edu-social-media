package com.eduSocialMedia.services;

import java.util.List;
import java.util.Optional;

import livekit.LivekitEgress.EgressInfo;
import livekit.LivekitModels;

/**
 * Wraps the LiveKit server API.
 * A failed call (network error or error response) throws LiveKitException, except when the room or participant
 * does not exist: then reads return an empty result and changes do nothing.
 * Publish sources use LiveKit's names: camera, microphone, screen_share, screen_share_audio.
 */
public interface LiveKitService {
  /**
   * Signs a token, valid for 10 minutes, to join one room.
   * With no publish sources the participant can only watch, listen and send data.
   */
  String createJoinToken(String roomName, String identity, String name, String metadataJson,
      List<String> publishSources);

  /**
   * Creates the room with the meeting limits (meeting.*) and the metadata.
   * Safe to call for a room that already exists, but that room keeps its metadata: use updateRoomMetadata.
   */
  void ensureRoom(String roomName, String metadataJson);

  boolean roomExists(String roomName);

  void deleteRoom(String roomName);

  List<LivekitModels.Room> listRooms();

  List<LivekitModels.ParticipantInfo> listParticipants(String roomName);

  Optional<LivekitModels.ParticipantInfo> getParticipant(String roomName, String identity);

  void removeParticipant(String roomName, String identity);

  void mutePublishedTrack(String roomName, String identity, String trackSid, boolean muted);

  void updateParticipantMetadata(String roomName, String identity, String metadataJson);

  /**
   * Replaces what the participant may publish. Subscribing and sending data stay allowed.
   */
  void updateParticipantPermission(String roomName, String identity, List<String> publishSources);

  void updateRoomMetadata(String roomName, String metadataJson);

  /**
   * Sends a reliable data message on the topic. An empty or null destination list sends it to the whole room.
   */
  void sendData(String roomName, String topic, String jsonPayload, List<String> destinationIdentities);

  /**
   * Starts recording the room (current speaker and shared screen, 720p) to that key of the storage bucket.
   * Unlike other changes, it fails when the room does not exist.
   */
  EgressInfo startRoomCompositeMp4(String roomName, String filepath);

  /**
   * Same with only the sound, as an OGG file.
   */
  EgressInfo startRoomCompositeAudio(String roomName, String filepath);

  /**
   * Does nothing when the recording has already stopped.
   */
  void stopEgress(String egressId);

  /**
   * LiveKit forgets a recording some time after it ended.
   */
  Optional<EgressInfo> getEgress(String egressId);

  /**
   * The URL browsers connect to (livekit.url).
   */
  String getClientUrl();
}
