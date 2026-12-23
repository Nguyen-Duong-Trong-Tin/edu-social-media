package com.eduSocialMedia.services.admin.impls;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.AdminMeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingFindDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingMessageResponseDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingStatsResponseDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingMessageRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository.RecordingTotals;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository.DailySessions;
import com.eduSocialMedia.repositories.MeetingSessionRepository.MeetingSessionSummary;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingMessageEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.MeetingAttendanceReportService;
import com.eduSocialMedia.services.MeetingDeletionService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.admin.AdminMeetingService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class AdminMeetingServiceImpl implements AdminMeetingService {
  private static final int STATS_DAYS = 30;

  private final MeetingConverter meetingConverter;
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingParticipantRepository meetingParticipantRepository;
  private final MeetingAttendanceRepository meetingAttendanceRepository;
  private final MeetingMessageRepository meetingMessageRepository;
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingAttendanceReportService reportService;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final MeetingDeletionService meetingDeletionService;
  private final MeetingTimeUtil meetingTimeUtil;
  private final AuditLogService auditLogService;

  AdminMeetingServiceImpl(MeetingConverter meetingConverter, MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingParticipantRepository meetingParticipantRepository,
      MeetingAttendanceRepository meetingAttendanceRepository, MeetingMessageRepository meetingMessageRepository,
      MeetingRecordingRepository meetingRecordingRepository, MeetingAttendanceReportService reportService,
      MeetingSessionLifecycleService meetingSessionLifecycleService, MeetingDeletionService meetingDeletionService,
      MeetingTimeUtil meetingTimeUtil, AuditLogService auditLogService) {
    this.meetingConverter = meetingConverter;
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.meetingAttendanceRepository = meetingAttendanceRepository;
    this.meetingMessageRepository = meetingMessageRepository;
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.reportService = reportService;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.meetingDeletionService = meetingDeletionService;
    this.meetingTimeUtil = meetingTimeUtil;
    this.auditLogService = auditLogService;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<AdminMeetingResponseDto>>> find(AdminMeetingFindDto query,
      Pageable pageable) {
    Page<MeetingEntity> pageResult = this.meetingRepository.findAll(this.meetingRepository.hasAdminCriteria(query),
        pageable);
    return ResponseDto.success(ResponseSpecification.of(pageResult, toDtos(pageResult.getContent())));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<MeetingStatsResponseDto>> getStats() {
    LocalDateTime now = this.meetingTimeUtil.now();
    LocalDate today = now.toLocalDate();
    LocalDate firstDay = today.minusDays(STATS_DAYS - 1);
    LocalDate firstOfMonth = today.withDayOfMonth(1);

    // The month can be one day longer than the days shown
    LocalDate from = firstDay.isBefore(firstOfMonth) ? firstDay : firstOfMonth;
    Map<LocalDate, DailySessions> days = this.meetingSessionRepository.countByDay(from.atStartOfDay(), now).stream()
        .collect(Collectors.toMap(DailySessions::getDay, Function.identity()));
    long secondsThisMonth = days.values().stream().filter(day -> !day.getDay().isBefore(firstOfMonth))
        .mapToLong(DailySessions::getSeconds).sum();
    DailySessions sessionsToday = days.get(today);
    RecordingTotals recordings = this.meetingRecordingRepository.sumReady();

    return ResponseDto.success(MeetingStatsResponseDto.builder()
        .liveMeetings(this.meetingSessionRepository.countByEndedAtIsNull())
        .liveParticipants(this.meetingAttendanceRepository.countInLiveSessions())
        .sessionsToday(sessionsToday == null ? 0L : sessionsToday.getSessions())
        .minutesThisMonth(toMinutes(secondsThisMonth))
        .recordingsCount(recordings.getRecordingCount())
        .recordingsBytes(recordings.getTotalBytes())
        .daily(IntStream.range(0, STATS_DAYS).mapToObj(firstDay::plusDays)
            .map(date -> {
              DailySessions day = days.get(date);
              return day == null ? new MeetingStatsResponseDto.Day(date, 0, 0)
                  : new MeetingStatsResponseDto.Day(date, day.getSessions(), toMinutes(day.getSeconds()));
            }).toList())
        .build());
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<AdminMeetingDetailResponseDto>> findById(Long id) {
    MeetingEntity meeting = this.meetingRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    return ResponseDto.success(AdminMeetingDetailResponseDto.builder()
        .meeting(toDtos(List.of(meeting)).getFirst())
        .sessions(this.reportService.toSessionDtos(
            this.meetingSessionRepository.findAllByMeetingIdOrderByStartedAtDesc(id)))
        .invitees(this.meetingConverter.toMeetingInviteeResponseDtos(
            this.meetingParticipantRepository.findAllByMeetingIdAndRoleInOrderByIdAsc(id,
                List.of(MeetingParticipantRoleEnum.CO_HOST, MeetingParticipantRoleEnum.INVITEE))))
        .build());
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<MeetingAttendanceResponseDto>>> findAttendance(Long id, Long sessionId) {
    MeetingSessionEntity session = findSession(id, sessionId);
    return session == null ? sessionNotFound() : ResponseDto.success(this.reportService.buildAttendance(session));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<?> exportAttendance(Long id, Long sessionId) {
    MeetingSessionEntity session = findSession(id, sessionId);
    return session == null ? sessionNotFound() : this.reportService.exportAttendance(session);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<AdminMeetingMessageResponseDto>>> findMessages(Long id, Long sessionId) {
    MeetingSessionEntity session = findSession(id, sessionId);
    return session == null ? sessionNotFound()
        : ResponseDto.success(this.meetingMessageRepository
            .findAllBySessionIdOrderByCreatedAtAscIdAsc(session.getId()).stream()
            .map(AdminMeetingServiceImpl::toMessageDto).toList());
  }

  // Not transactional: it calls LiveKit, which must not hold a database connection
  @Override
  public ResponseEntity<ResponseDto<Object>> end(Long id) {
    MeetingEntity meeting = this.meetingRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingSessionLifecycleService.endActiveSession(meeting)) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    this.auditLogService.recordDone(AuditActionEnum.END_MEETING, AuditTargetEnum.MEETING, id, meeting.getTitle(), null);
    return ResponseDto.success(null);
  }

  // Not transactional, like end
  @Override
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    MeetingEntity meeting = this.meetingRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    this.meetingDeletionService.delete(meeting);
    this.auditLogService.recordDone(AuditActionEnum.DELETE, AuditTargetEnum.MEETING, id, meeting.getTitle(), null);
    return ResponseDto.success(null);
  }

  private List<AdminMeetingResponseDto> toDtos(List<MeetingEntity> meetings) {
    List<Long> ids = meetings.stream().map(MeetingEntity::getId).toList();
    Map<Long, MeetingSessionEntity> activeSessions = this.meetingSessionRepository
        .findAllByMeetingIdInAndEndedAtIsNull(ids).stream()
        .collect(Collectors.toMap(session -> session.getMeeting().getId(), Function.identity()));
    Map<Long, MeetingSessionSummary> summaries = this.meetingSessionRepository.summarize(ids).stream()
        .collect(Collectors.toMap(MeetingSessionSummary::getMeetingId, Function.identity()));

    return meetings.stream().map(meeting -> {
      MeetingSessionSummary summary = summaries.get(meeting.getId());
      return this.meetingConverter.toAdminMeetingResponseDto(meeting, activeSessions.get(meeting.getId()),
          summary == null ? 0 : summary.getSessionCount(), summary == null ? null : summary.getLastSessionAt());
    }).toList();
  }

  private MeetingSessionEntity findSession(Long meetingId, Long sessionId) {
    return this.meetingRepository.findByIdAndIsDeletedFalse(meetingId)
        .flatMap(meeting -> this.meetingSessionRepository.findByIdAndMeetingId(sessionId, meeting.getId()))
        .orElse(null);
  }

  private static <T> ResponseEntity<ResponseDto<T>> sessionNotFound() {
    return ResponseDto.notFound("Session not found");
  }

  private static AdminMeetingMessageResponseDto toMessageDto(MeetingMessageEntity message) {
    UserEntity user = message.getUser();
    return AdminMeetingMessageResponseDto.builder()
        .id(message.getId())
        .sessionId(message.getSession().getId())
        .userId(user.getId())
        .fullName(user.getFullName())
        .avatar(user.getAvatar())
        .content(message.getContent())
        .deleted(message.getIsDeleted())
        .createdAt(message.getCreatedAt())
        .build();
  }

  private static long toMinutes(long seconds) {
    return Math.round(seconds / 60.0);
  }
}
