package com.eduSocialMedia.services.client.impls;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.converters.MeetingRecordingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.client.ClientMeetingRecordingService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * No method here is transactional: they call LiveKit or the storage, which must not hold a database connection.
 */
@Slf4j
@Service
public class ClientMeetingRecordingServiceImpl implements ClientMeetingRecordingService {
  private static final DateTimeFormatter KEY_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
  private static final List<MeetingRecordingStatusEnum> UNFINISHED = List.of(MeetingRecordingStatusEnum.STARTING,
      MeetingRecordingStatusEnum.RECORDING);

  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingRecordingConverter meetingRecordingConverter;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingArchiveAccessUtil meetingArchiveAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final LiveKitService liveKitService;
  private final MeetingRecordingService meetingRecordingService;
  private final MeetingRoomStateService meetingRoomStateService;

  ClientMeetingRecordingServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingRecordingRepository meetingRecordingRepository,
      MeetingRecordingConverter meetingRecordingConverter, MeetingAccessUtil meetingAccessUtil,
      MeetingArchiveAccessUtil meetingArchiveAccessUtil, MeetingTimeUtil meetingTimeUtil,
      LiveKitService liveKitService, MeetingRecordingService meetingRecordingService,
      MeetingRoomStateService meetingRoomStateService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.meetingRecordingConverter = meetingRecordingConverter;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingArchiveAccessUtil = meetingArchiveAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.liveKitService = liveKitService;
    this.meetingRecordingService = meetingRecordingService;
    this.meetingRoomStateService = meetingRoomStateService;
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> start(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    if (this.meetingRecordingRepository.findFirstBySessionIdAndStatusIn(session.getId(), UNFINISHED).isPresent()) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.ALREADY_RECORDING));
    }

    String key = "recordings/" + code + "/" + session.getId() + "/" + KEY_TIME.format(this.meetingTimeUtil.now());
    String videoKey = key + ".mp4";
    String egressId = this.liveKitService.startRoomCompositeMp4(session.getLivekitRoom(), videoKey).getEgressId();

    // Saved before anything else is started: LiveKit's first reports arrive within seconds
    MeetingRecordingEntity recording;
    try {
      recording = this.meetingRecordingRepository.saveAndFlush(MeetingRecordingEntity.builder()
          .meeting(meeting)
          .session(session)
          .startedBy(me)
          .egressId(egressId)
          .status(MeetingRecordingStatusEnum.STARTING)
          .storageKey(videoKey)
          .build());
    } catch (RuntimeException ex) {
      // Nobody would know about this file
      stopQuietly(egressId);
      if (ex instanceof DataIntegrityViolationException) {
        // Another host started one at the same moment
        return ResponseDto.conflict(List.of(MeetingErrorCode.ALREADY_RECORDING));
      }
      throw ex;
    }

    updateRoom(meeting);
    startAudio(recording, session.getLivekitRoom(), key + ".ogg");
    return ResponseDto.created(this.meetingRecordingConverter.toResponseDto(recording));
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> stop(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    MeetingRecordingEntity recording = session == null ? null
        : this.meetingRecordingRepository.findRunning(session.getId()).orElse(null);
    if (recording == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.NOT_RECORDING));
    }

    this.liveKitService.stopEgress(recording.getEgressId());
    stopQuietly(recording.getAudioEgressId());
    this.meetingRecordingRepository.markStopped(recording.getId(), this.meetingTimeUtil.now());
    updateRoom(meeting);
    return ResponseDto.success(this.meetingRecordingConverter.toResponseDto(
        this.meetingRecordingRepository.findByIdAndIsDeletedFalse(recording.getId()).orElse(recording)));
  }

  @Override
  public ResponseEntity<ResponseDto<List<MeetingRecordingResponseDto>>> find(String code, Long sessionId,
      UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    Predicate<Long> viewable = this.meetingArchiveAccessUtil.findViewableSessions(meeting, me.getId());
    if (viewable == null || (sessionId != null && !viewable.test(sessionId))) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.ACCESS_DENIED));
    }
    return ResponseDto.success(this.meetingRecordingRepository
        .findAllByMeetingIdAndIsDeletedFalseOrderByCreatedAtDescIdDesc(meeting.getId()).stream()
        .filter(recording -> sessionId == null || recording.getSession().getId().equals(sessionId))
        .filter(recording -> viewable.test(recording.getSession().getId()))
        .map(this.meetingRecordingConverter::toResponseDto)
        .toList());
  }

  @Override
  public ResponseEntity<ResponseDto<PlaybackUrlResponseDto>> getPlaybackUrl(Long id, boolean download,
      UserEntity me) {
    MeetingRecordingEntity recording = findRecording(id);
    if (recording == null) {
      return ResponseDto.notFound("Recording not found");
    }
    if (!this.meetingArchiveAccessUtil.canView(recording.getMeeting(), recording.getSession().getId(),
        me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.ACCESS_DENIED));
    }
    if (recording.getStatus() != MeetingRecordingStatusEnum.READY) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.RECORDING_NOT_READY));
    }
    return ResponseDto.success(this.meetingRecordingService.createPlaybackUrl(recording, download));
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> delete(Long id, UserEntity me) {
    MeetingRecordingEntity recording = findRecording(id);
    if (recording == null) {
      return ResponseDto.notFound("Recording not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(recording.getMeeting(), me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    // The recorder would upload the files after they were deleted
    if (UNFINISHED.contains(recording.getStatus())) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.RECORDING_NOT_READY));
    }
    this.meetingRecordingService.delete(recording);
    return ResponseDto.success(null);
  }

  private MeetingSessionEntity findActiveSession(MeetingEntity meeting) {
    return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
  }

  private MeetingRecordingEntity findRecording(Long id) {
    return this.meetingRecordingRepository.findByIdAndIsDeletedFalse(id)
        .filter(recording -> !Boolean.TRUE.equals(recording.getMeeting().getIsDeleted()))
        .orElse(null);
  }

  /**
   * A failure is only logged: the AI notes need the separate sound file, but the video is worth keeping without it.
   */
  private void startAudio(MeetingRecordingEntity recording, String roomName, String key) {
    String egressId;
    try {
      egressId = this.liveKitService.startRoomCompositeAudio(roomName, key).getEgressId();
    } catch (LiveKitException ex) {
      log.warn("Recording {} has no sound file: {}", recording.getId(), ex.getMessage());
      return;
    }
    if (this.meetingRecordingRepository.addAudio(recording.getId(), egressId, key) == 0) {
      stopQuietly(egressId);
      return;
    }
    recording.setAudioStorageKey(key);
  }

  private void stopQuietly(String egressId) {
    if (egressId == null) {
      return;
    }
    try {
      this.liveKitService.stopEgress(egressId);
    } catch (LiveKitException ex) {
      log.warn("Could not stop egress {}: {}", egressId, ex.getMessage());
    }
  }

  /**
   * The recording did start or stop, so a failure here must not look like the opposite. The room is updated again
   * when LiveKit reports on the recording.
   */
  private void updateRoom(MeetingEntity meeting) {
    try {
      this.meetingRoomStateService.pushRoomMetadata(meeting);
    } catch (LiveKitException ex) {
      log.warn("Could not update the recording state of meeting {}: {}", meeting.getId(), ex.getMessage());
    }
  }
}
