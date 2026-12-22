package com.eduSocialMedia.services.impls;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MeetingRoomStateServiceImpl implements MeetingRoomStateService {
  private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {
  };

  private final MeetingSessionRepository meetingSessionRepository;
  private final LiveKitService liveKitService;
  private final ObjectMapper objectMapper;

  public MeetingRoomStateServiceImpl(MeetingSessionRepository meetingSessionRepository, LiveKitService liveKitService,
      ObjectMapper objectMapper) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.liveKitService = liveKitService;
    this.objectMapper = objectMapper;
  }

  @Override
  public String buildRoomMetadata(MeetingEntity meeting, MeetingSessionEntity session) {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("accessType", meeting.getAccessType());
    settings.put("allowScreenShare", meeting.getAllowScreenShare());
    settings.put("allowChat", meeting.getAllowChat());
    settings.put("allowReactions", meeting.getAllowReactions());
    settings.put("allowMicrophone", meeting.getAllowMicrophone());
    settings.put("allowCamera", meeting.getAllowCamera());
    settings.put("muteOnEntry", meeting.getMuteOnEntry());

    Map<String, Object> recording = new LinkedHashMap<>();
    recording.put("active", false);
    recording.put("recordingId", null);
    recording.put("startedByName", null);

    Map<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("meetingId", meeting.getId());
    metadata.put("code", meeting.getCode());
    metadata.put("sessionId", session.getId());
    metadata.put("title", meeting.getTitle());
    metadata.put("settings", settings);
    metadata.put("recording", recording);
    metadata.put("captions", Map.of("active", false));
    metadata.put("transcript", Map.of("active", false));
    metadata.put("notes", Map.of("active", false));
    return toJson(metadata);
  }

  @Override
  public void pushRoomMetadata(MeetingEntity meeting) {
    this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId())
        .ifPresent(session -> this.liveKitService.updateRoomMetadata(session.getLivekitRoom(),
            buildRoomMetadata(meeting, session)));
  }

  @Override
  public String buildParticipantMetadata(UserEntity user, MeetingRoleEnum role, Long handRaisedAt) {
    Map<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("userId", user.getId());
    metadata.put("fullName", user.getFullName());
    metadata.put("avatar", user.getAvatar());
    metadata.put("role", role);
    metadata.put("handRaisedAt", handRaisedAt);
    metadata.put("guest", false);
    return toJson(metadata);
  }

  @Override
  public Map<String, Object> parseParticipantMetadata(String json) {
    if (json == null || json.isBlank()) {
      return Map.of();
    }
    try {
      Map<String, Object> metadata = this.objectMapper.readValue(json, JSON_OBJECT);
      return metadata == null ? Map.of() : metadata;
    } catch (JsonProcessingException ex) {
      log.warn("Invalid participant metadata: {}", ex.getOriginalMessage());
      return Map.of();
    }
  }

  private String toJson(Map<String, Object> metadata) {
    try {
      return this.objectMapper.writeValueAsString(metadata);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Could not write LiveKit metadata", ex);
    }
  }
}
