package com.eduSocialMedia.services.client.impls;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentsCreateDto.Segment;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.MeetingTranscriptSegmentRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.MeetingTranscriptSegmentEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.client.ClientMeetingTranscriptService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.MeetingTranscriptLimitUtil;

/**
 * Not transactional: the repositories commit each change before LiveKit tells the room about it.
 */
@Service
public class ClientMeetingTranscriptServiceImpl implements ClientMeetingTranscriptService {
  /** How long after the end the browsers may still send what they have collected. */
  static final Duration GRACE = Duration.ofSeconds(15);

  private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");
  private static final DateTimeFormatter LINE_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAttendanceRepository meetingAttendanceRepository;
  private final MeetingTranscriptSegmentRepository segmentRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingArchiveAccessUtil meetingArchiveAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final MeetingTranscriptLimitUtil meetingTranscriptLimitUtil;
  private final MeetingRoomStateService meetingRoomStateService;

  ClientMeetingTranscriptServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingAttendanceRepository meetingAttendanceRepository,
      MeetingTranscriptSegmentRepository segmentRepository, MeetingAccessUtil meetingAccessUtil,
      MeetingArchiveAccessUtil meetingArchiveAccessUtil, MeetingTimeUtil meetingTimeUtil,
      MeetingTranscriptLimitUtil meetingTranscriptLimitUtil,
      MeetingRoomStateService meetingRoomStateService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAttendanceRepository = meetingAttendanceRepository;
    this.segmentRepository = segmentRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingArchiveAccessUtil = meetingArchiveAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.meetingTranscriptLimitUtil = meetingTranscriptLimitUtil;
    this.meetingRoomStateService = meetingRoomStateService;
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> setCaptions(String code, boolean enabled, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    if (!isInMeeting(meeting, session, me)) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_IN_MEETING));
    }
    if (!enabled && !this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }

    this.meetingSessionRepository.setCaptionsActive(session.getId(), enabled);
    this.meetingRoomStateService.pushRoomMetadata(meeting);
    return ResponseDto.success(null);
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> start(String code, UserEntity me) {
    return changeTranscript(code, me,
        session -> this.meetingSessionRepository.startTranscript(session.getId(), this.meetingTimeUtil.now()));
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> stop(String code, UserEntity me) {
    return changeTranscript(code, me,
        session -> this.meetingSessionRepository.stopTranscript(session.getId(), this.meetingTimeUtil.now()));
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> addSegments(String code, List<Segment> segments, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    LocalDateTime now = this.meetingTimeUtil.now();
    MeetingSessionEntity session = this.meetingSessionRepository
        .findFirstByMeetingIdOrderByStartedAtDescIdDesc(meeting.getId())
        .filter(latest -> latest.getEndedAt() == null || latest.getEndedAt().isAfter(now.minus(GRACE)))
        .orElse(null);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    boolean isAllowed = session.getEndedAt() == null
        ? isInMeeting(meeting, session, me)
        : this.meetingAttendanceRepository.existsBySessionIdAndUserId(session.getId(), me.getId());
    if (!isAllowed) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_IN_MEETING));
    }
    LocalDateTime stoppedAt = session.getTranscriptStoppedAt();
    if (session.getTranscriptStartedAt() == null
        || (stoppedAt != null && !stoppedAt.isAfter(now.minus(GRACE)))) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.TRANSCRIPT_NOT_ACTIVE));
    }
    if (!this.meetingTranscriptLimitUtil.tryAcquire(me.getId(), now)) {
      return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
    }

    LocalDateTime endedAt = session.getEndedAt() == null ? now : session.getEndedAt();
    LocalDateTime latest = stoppedAt == null ? endedAt : stoppedAt;
    this.segmentRepository.saveAll(segments.stream()
        .map(segment -> MeetingTranscriptSegmentEntity.builder()
            .session(session)
            .user(me)
            // One line each in the exported file. PostgreSQL refuses the null character
            .text(segment.getText().replace("\0", "").replaceAll("\\s+", " ").strip())
            .lang(segment.getLang())
            .spokenAt(clamp(this.meetingTimeUtil.fromEpoch(segment.getSpokenAt()), session.getStartedAt(), latest))
            .build())
        .filter(segment -> !segment.getText().isEmpty())
        .toList());
    return ResponseDto.success(null);
  }

  @Override
  public ResponseEntity<ResponseDto<List<MeetingTranscriptSegmentResponseDto>>> find(String code, Long sessionId,
      UserEntity me) {
    return withSession(code, sessionId, me, session -> ResponseDto.success(findSegments(session).stream()
        .map(segment -> MeetingTranscriptSegmentResponseDto.builder()
            .id(segment.getId())
            .userId(segment.getUser().getId())
            .fullName(segment.getUser().getFullName())
            .text(segment.getText())
            .lang(segment.getLang())
            .spokenAt(segment.getSpokenAt())
            .build())
        .toList()));
  }

  @Override
  public ResponseEntity<?> export(String code, Long sessionId, UserEntity me) {
    ResponseEntity<ResponseDto<MeetingSessionEntity>> found = withSession(code, sessionId, me,
        session -> ResponseDto.success(session));
    if (!found.getStatusCode().is2xxSuccessful()) {
      return found;
    }

    MeetingSessionEntity session = found.getBody().getData();
    String text = findSegments(session).stream()
        .map(segment -> "[" + LINE_TIME.format(segment.getSpokenAt()) + "] " + segment.getUser().getFullName() + ": "
            + segment.getText() + "\r\n")
        .collect(Collectors.joining());
    String fileName = "ban-chep-loi-" + code + "-" + FILE_TIME.format(session.getStartedAt()) + ".txt";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(fileName).build().toString())
        .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
        .body(text.getBytes(StandardCharsets.UTF_8));
  }

  private ResponseEntity<ResponseDto<Object>> changeTranscript(String code, UserEntity me,
      Function<MeetingSessionEntity, Integer> change) {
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
    // Asking for what is already so is fine, and tells the room again
    change.apply(session);
    this.meetingRoomStateService.pushRoomMetadata(meeting);
    return ResponseDto.success(null);
  }

  /**
   * Runs the action on a session of that meeting, for hosts and for those who attended it.
   */
  private <T> ResponseEntity<ResponseDto<T>> withSession(String code, Long sessionId, UserEntity me,
      Function<MeetingSessionEntity, ResponseEntity<ResponseDto<T>>> action) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingArchiveAccessUtil.isHostOrAttendee(meeting, sessionId, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.ACCESS_DENIED));
    }
    MeetingSessionEntity session = this.meetingSessionRepository.findByIdAndMeetingId(sessionId, meeting.getId())
        .orElse(null);
    if (session == null) {
      return ResponseDto.notFound("Session not found");
    }
    return action.apply(session);
  }

  private List<MeetingTranscriptSegmentEntity> findSegments(MeetingSessionEntity session) {
    return this.segmentRepository.findAllBySessionIdOrderBySpokenAtAscIdAsc(session.getId());
  }

  private MeetingSessionEntity findActiveSession(MeetingEntity meeting) {
    return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
  }

  private boolean isInMeeting(MeetingEntity meeting, MeetingSessionEntity session, UserEntity me) {
    return this.meetingAccessUtil.resolveJoinMode(meeting, me.getId(), session) == MeetingJoinModeEnum.DIRECT;
  }

  /**
   * The clock of the user's device can be wrong.
   */
  private static LocalDateTime clamp(LocalDateTime time, LocalDateTime min, LocalDateTime max) {
    if (time.isBefore(min)) {
      return min;
    }
    return time.isAfter(max) ? max : time;
  }
}
