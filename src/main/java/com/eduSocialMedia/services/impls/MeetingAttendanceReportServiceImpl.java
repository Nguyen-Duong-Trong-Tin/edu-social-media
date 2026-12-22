package com.eduSocialMedia.services.impls;

import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingSessionResponseDto;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository.SessionParticipantCount;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingPollRepository;
import com.eduSocialMedia.repositories.MeetingPollRepository.SessionPollCount;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository.SessionRecordingCount;
import com.eduSocialMedia.repositories.MeetingTranscriptSegmentRepository;
import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingAttendanceReportService;
import com.eduSocialMedia.utils.CsvUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class MeetingAttendanceReportServiceImpl implements MeetingAttendanceReportService {
  private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");
  private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  private final MeetingAttendanceRepository meetingAttendanceRepository;
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingTranscriptSegmentRepository segmentRepository;
  private final MeetingNotesRepository meetingNotesRepository;
  private final MeetingPollRepository meetingPollRepository;
  private final MeetingTimeUtil meetingTimeUtil;

  MeetingAttendanceReportServiceImpl(MeetingAttendanceRepository meetingAttendanceRepository,
      MeetingRecordingRepository meetingRecordingRepository, MeetingTranscriptSegmentRepository segmentRepository,
      MeetingNotesRepository meetingNotesRepository, MeetingPollRepository meetingPollRepository,
      MeetingTimeUtil meetingTimeUtil) {
    this.meetingAttendanceRepository = meetingAttendanceRepository;
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.segmentRepository = segmentRepository;
    this.meetingNotesRepository = meetingNotesRepository;
    this.meetingPollRepository = meetingPollRepository;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Override
  public List<MeetingSessionResponseDto> toSessionDtos(List<MeetingSessionEntity> sessions) {
    List<Long> sessionIds = sessions.stream().map(MeetingSessionEntity::getId).toList();
    Map<Long, Integer> participantCounts = this.meetingAttendanceRepository
        .countParticipants(sessionIds).stream()
        .collect(Collectors.toMap(SessionParticipantCount::getSessionId,
            SessionParticipantCount::getParticipantCount));
    Map<Long, Integer> recordingCounts = this.meetingRecordingRepository.countRecordings(sessionIds).stream()
        .collect(Collectors.toMap(SessionRecordingCount::getSessionId, SessionRecordingCount::getRecordingCount));
    Map<Long, Integer> pollCounts = this.meetingPollRepository.countPolls(sessionIds).stream()
        .collect(Collectors.toMap(SessionPollCount::getSessionId, SessionPollCount::getPollCount));
    Set<Long> withTranscript = this.segmentRepository.findSessionIds(sessionIds);
    Set<Long> withNotes = this.meetingNotesRepository.findSessionIds(sessionIds);
    LocalDateTime now = this.meetingTimeUtil.now();

    return sessions.stream().map(session -> {
      UserEntity startedBy = session.getStartedBy();
      return MeetingSessionResponseDto.builder()
          .id(session.getId())
          .meetingId(session.getMeeting().getId())
          .meetingCode(session.getMeeting().getCode())
          .meetingTitle(session.getMeeting().getTitle())
          .startedAt(session.getStartedAt())
          .endedAt(session.getEndedAt())
          .durationSeconds(secondsBetween(session.getStartedAt(), endOf(session, now)))
          .startedById(startedBy == null ? null : startedBy.getId())
          .startedByName(startedBy == null ? null : startedBy.getFullName())
          .participantCount(participantCounts.getOrDefault(session.getId(), 0))
          .recordingCount(recordingCounts.getOrDefault(session.getId(), 0))
          .pollCount(pollCounts.getOrDefault(session.getId(), 0))
          .hasTranscript(withTranscript.contains(session.getId()))
          .hasNotes(withNotes.contains(session.getId()))
          .build();
    }).toList();
  }

  @Override
  public List<MeetingAttendanceResponseDto> buildAttendance(MeetingSessionEntity session) {
    LocalDateTime end = endOf(session, this.meetingTimeUtil.now());
    Collator vietnamese = Collator.getInstance(Locale.of("vi", "VN"));

    return this.meetingAttendanceRepository.findAllBySessionId(session.getId()).stream()
        .collect(Collectors.groupingBy(attendance -> attendance.getUser().getId()))
        .values().stream()
        .map(attendances -> toAttendanceDto(attendances, end))
        .sorted(Comparator.comparing(MeetingAttendanceResponseDto::getFullName, vietnamese)
            .thenComparing(MeetingAttendanceResponseDto::getUserId))
        .toList();
  }

  @Override
  public ResponseEntity<byte[]> exportAttendance(MeetingSessionEntity session) {
    String fileName = "diem-danh-" + session.getMeeting().getCode() + "-" + FILE_TIME.format(session.getStartedAt())
        + ".csv";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(fileName).build().toString())
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(toCsv(buildAttendance(session)));
  }

  @Override
  public byte[] toCsv(List<MeetingAttendanceResponseDto> attendance) {
    List<List<?>> rows = new ArrayList<>();
    rows.add(List.of("STT", "Họ tên", "Email", "Vào lúc", "Rời lúc", "Tổng thời gian (phút)", "Số lần vào"));
    for (MeetingAttendanceResponseDto item : attendance) {
      rows.add(List.of(rows.size(), item.getFullName(), item.getEmail(), CSV_TIME.format(item.getFirstJoinedAt()),
          item.getLastLeftAt() == null ? "" : CSV_TIME.format(item.getLastLeftAt()),
          Math.round(item.getTotalSeconds() / 60.0), item.getJoinCount()));
    }
    return CsvUtil.toCsv(rows);
  }

  private MeetingAttendanceResponseDto toAttendanceDto(List<MeetingAttendanceEntity> attendances,
      LocalDateTime sessionEnd) {
    UserEntity user = attendances.get(0).getUser();
    boolean stillIn = attendances.stream().anyMatch(attendance -> attendance.getLeftAt() == null);

    return MeetingAttendanceResponseDto.builder()
        .userId(user.getId())
        .fullName(user.getFullName())
        .email(user.getEmail())
        .avatar(user.getAvatar())
        .firstJoinedAt(attendances.stream().map(MeetingAttendanceEntity::getJoinedAt)
            .min(Comparator.naturalOrder()).orElseThrow())
        .lastLeftAt(stillIn ? null
            : attendances.stream().map(MeetingAttendanceEntity::getLeftAt).max(Comparator.naturalOrder())
                .orElseThrow())
        .totalSeconds(attendances.stream()
            .mapToLong(attendance -> secondsBetween(attendance.getJoinedAt(),
                attendance.getLeftAt() == null ? sessionEnd : attendance.getLeftAt()))
            .sum())
        .joinCount(attendances.size())
        .build();
  }

  private static LocalDateTime endOf(MeetingSessionEntity session, LocalDateTime now) {
    return session.getEndedAt() == null ? now : session.getEndedAt();
  }

  private static long secondsBetween(LocalDateTime start, LocalDateTime end) {
    return Math.max(0, Duration.between(start, end).toSeconds());
  }
}
