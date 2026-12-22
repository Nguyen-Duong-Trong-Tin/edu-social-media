package com.eduSocialMedia.services.impls;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import livekit.LivekitModels.ParticipantInfo;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MeetingRoomStateServiceImpl implements MeetingRoomStateService {
  private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {
  };

  private static final String ROLE = "role";
  private static final String HAND_RAISED_AT = "handRaisedAt";
  private static final String BREAKOUT_ID = "breakoutId";

  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingNotesRepository meetingNotesRepository;
  private final LiveKitService liveKitService;
  private final ObjectMapper objectMapper;

  public MeetingRoomStateServiceImpl(MeetingSessionRepository meetingSessionRepository,
      MeetingRecordingRepository meetingRecordingRepository, MeetingNotesRepository meetingNotesRepository,
      LiveKitService liveKitService, ObjectMapper objectMapper) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.meetingNotesRepository = meetingNotesRepository;
    this.liveKitService = liveKitService;
    this.objectMapper = objectMapper;
  }

  @Override
  public String buildRoomMetadata(MeetingEntity meeting, MeetingSessionEntity session) {
    MeetingRecordingEntity running = this.meetingRecordingRepository.findRunning(session.getId()).orElse(null);
    Map<String, Object> metadata = describe(meeting, session, running);
    metadata.put("captions", Map.of("active", session.getCaptionsActive()));
    metadata.put("transcript", Map.of("active", session.isTranscriptActive()));
    metadata.put("notes", Map.of("active", this.meetingNotesRepository.existsBySessionId(session.getId())));
    return toJson(metadata);
  }

  @Override
  public String buildBreakoutMetadata(MeetingEntity meeting, MeetingSessionEntity session, Long breakoutId) {
    Map<String, Object> metadata = describe(meeting, session, null);
    metadata.put("captions", Map.of("active", false));
    metadata.put("transcript", Map.of("active", false));
    metadata.put("notes", Map.of("active", false));
    metadata.put(BREAKOUT_ID, breakoutId);
    return toJson(metadata);
  }

  private static Map<String, Object> describe(MeetingEntity meeting, MeetingSessionEntity session,
      MeetingRecordingEntity recordingOrNull) {
    Map<String, Object> settings = new LinkedHashMap<>();
    settings.put("accessType", meeting.getAccessType());
    settings.put("allowScreenShare", meeting.getAllowScreenShare());
    settings.put("allowChat", meeting.getAllowChat());
    settings.put("allowReactions", meeting.getAllowReactions());
    settings.put("allowMicrophone", meeting.getAllowMicrophone());
    settings.put("allowCamera", meeting.getAllowCamera());
    settings.put("muteOnEntry", meeting.getMuteOnEntry());
    settings.put("allowGuests", meeting.getAllowGuests());

    UserEntity startedBy = recordingOrNull == null ? null : recordingOrNull.getStartedBy();
    Map<String, Object> recording = new LinkedHashMap<>();
    recording.put("active", recordingOrNull != null);
    recording.put("recordingId", recordingOrNull == null ? null : recordingOrNull.getId());
    recording.put("startedByName", startedBy == null ? null : startedBy.getFullName());

    Map<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("meetingId", meeting.getId());
    metadata.put("code", meeting.getCode());
    metadata.put("sessionId", session.getId());
    metadata.put("title", meeting.getTitle());
    metadata.put("settings", settings);
    metadata.put("recording", recording);
    return metadata;
  }

  @Override
  public void pushRoomMetadata(MeetingEntity meeting) {
    this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId())
        .ifPresent(session -> this.liveKitService.updateRoomMetadata(session.getLivekitRoom(),
            buildRoomMetadata(meeting, session)));
  }

  @Override
  public String buildParticipantMetadata(UserEntity user, MeetingRoleEnum role, Long handRaisedAt) {
    return toJson(describe(user, role, handRaisedAt));
  }

  @Override
  public String buildBreakoutParticipantMetadata(UserEntity user, MeetingRoleEnum role, Long breakoutId) {
    Map<String, Object> metadata = describe(user, role, null);
    metadata.put(BREAKOUT_ID, breakoutId);
    return toJson(metadata);
  }

  @Override
  public String buildGuestMetadata(String displayName) {
    return toJson(describe(null, displayName, null, MeetingRoleEnum.PARTICIPANT, null));
  }

  private static Map<String, Object> describe(UserEntity user, MeetingRoleEnum role, Long handRaisedAt) {
    return describe(user.getId(), user.getFullName(), user.getAvatar(), role, handRaisedAt);
  }

  private static Map<String, Object> describe(Long userIdOrNull, String fullName, String avatar,
      MeetingRoleEnum role, Long handRaisedAt) {
    Map<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("userId", userIdOrNull);
    metadata.put("fullName", fullName);
    metadata.put("avatar", avatar);
    metadata.put(ROLE, role);
    metadata.put(HAND_RAISED_AT, handRaisedAt);
    metadata.put("guest", userIdOrNull == null);
    return metadata;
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

  @Override
  public MeetingRoleEnum roleOf(ParticipantInfo participant) {
    Object role = parseParticipantMetadata(participant.getMetadata()).get(ROLE);
    for (MeetingRoleEnum value : MeetingRoleEnum.values()) {
      if (value.name().equals(role)) {
        return value;
      }
    }
    return MeetingRoleEnum.PARTICIPANT;
  }

  @Override
  public void updateRole(String roomName, ParticipantInfo participant, MeetingRoleEnum role) {
    updateParticipantMetadata(roomName, participant, ROLE, role);
  }

  @Override
  public void updateHand(String roomName, ParticipantInfo participant, boolean raised) {
    boolean isRaised = parseParticipantMetadata(participant.getMetadata()).get(HAND_RAISED_AT) != null;
    if (isRaised != raised) {
      updateParticipantMetadata(roomName, participant, HAND_RAISED_AT, raised ? System.currentTimeMillis() : null);
    }
  }

  private void updateParticipantMetadata(String roomName, ParticipantInfo participant, String field, Object value) {
    String identity = participant.getIdentity();
    Map<String, Object> metadata = new LinkedHashMap<>();
    // Defaults, for metadata that is missing or invalid
    metadata.put("userId", LiveKitIdentityUtil.userIdOf(identity));
    metadata.put("fullName", participant.getName());
    metadata.put("avatar", null);
    metadata.put(ROLE, MeetingRoleEnum.PARTICIPANT);
    metadata.put(HAND_RAISED_AT, null);
    metadata.put("guest", LiveKitIdentityUtil.userIdOf(identity) == null);
    metadata.putAll(parseParticipantMetadata(participant.getMetadata()));
    metadata.put(field, value);
    this.liveKitService.updateParticipantMetadata(roomName, identity, toJson(metadata));
  }

  private String toJson(Map<String, Object> metadata) {
    try {
      return this.objectMapper.writeValueAsString(metadata);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Could not write LiveKit metadata", ex);
    }
  }
}
