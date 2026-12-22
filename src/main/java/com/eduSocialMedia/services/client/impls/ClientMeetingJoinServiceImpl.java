package com.eduSocialMedia.services.client.impls;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.MeetingSessionWriter;
import com.eduSocialMedia.services.client.ClientMeetingJoinService;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

/**
 * No method here is transactional: they all call LiveKit, which must not hold a database connection.
 */
@Service
public class ClientMeetingJoinServiceImpl implements ClientMeetingJoinService {
  // The room of a younger session may not exist yet: another request is about to create it
  private static final int NEW_SESSION_SECONDS = 30;

  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingBreakoutRoomRepository breakoutRoomRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final MeetingSessionWriter meetingSessionWriter;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final LiveKitService liveKitService;

  ClientMeetingJoinServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingBreakoutRoomRepository breakoutRoomRepository,
      MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil,
      MeetingSessionWriter meetingSessionWriter, MeetingSessionLifecycleService meetingSessionLifecycleService,
      MeetingRoomStateService meetingRoomStateService, LiveKitService liveKitService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.breakoutRoomRepository = breakoutRoomRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.meetingSessionWriter = meetingSessionWriter;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.liveKitService = liveKitService;
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingJoinResponseDto>> join(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }

    MeetingSessionEntity session = findLiveSession(meeting);
    MeetingJoinModeEnum joinMode = this.meetingAccessUtil.resolveJoinMode(meeting, me.getId(), session);
    if (joinMode != MeetingJoinModeEnum.DIRECT) {
      return ResponseDto.forbidden(List.of(errorCodeOf(joinMode)));
    }

    if (session == null) {
      session = this.meetingSessionWriter.createSession(meeting, me);
    }
    String roomName = session.getLivekitRoom();
    this.liveKitService.ensureRoom(roomName, this.meetingRoomStateService.buildRoomMetadata(meeting, session));

    MeetingRoleEnum role = this.meetingAccessUtil.resolveRole(meeting, me.getId());
    String identity = LiveKitIdentityUtil.identityOf(me.getId());
    String token = this.liveKitService.createJoinToken(roomName, identity, me.getFullName(),
        this.meetingRoomStateService.buildParticipantMetadata(me, role, null),
        this.meetingAccessUtil.publishSources(meeting, role));

    return ResponseDto.success(MeetingJoinResponseDto.builder()
        .serverUrl(this.liveKitService.getClientUrl())
        .token(token)
        .identity(identity)
        .roomName(roomName)
        .sessionId(session.getId())
        .role(role)
        .build());
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> end(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    if (!this.meetingSessionLifecycleService.endActiveSession(meeting)) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    return ResponseDto.success(null);
  }

  /**
   * The running session, or null. A session whose room is gone (its webhook was late or lost) is ended here, unless
   * everybody is in a breakout room.
   */
  private MeetingSessionEntity findLiveSession(MeetingEntity meeting) {
    MeetingSessionEntity session = this.meetingSessionRepository
        .findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
    if (session == null || this.liveKitService.roomExists(session.getLivekitRoom())
        || session.getStartedAt().isAfter(this.meetingTimeUtil.now().minusSeconds(NEW_SESSION_SECONDS))
        || this.breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(session.getId())) {
      return session;
    }
    this.meetingSessionLifecycleService.endSession(session, this.meetingTimeUtil.now());
    return null;
  }

  private static String errorCodeOf(MeetingJoinModeEnum joinMode) {
    return switch (joinMode) {
      case ASK -> MeetingErrorCode.ASK_TO_JOIN;
      case WAIT_FOR_HOST -> MeetingErrorCode.WAIT_FOR_HOST;
      case DENIED, DIRECT -> MeetingErrorCode.ACCESS_DENIED;
    };
  }
}
