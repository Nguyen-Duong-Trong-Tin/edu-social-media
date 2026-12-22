package com.eduSocialMedia.services.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingPollRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingTranscriptSegmentRepository;
import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class MeetingAttendanceReportServiceImplTest {
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingAttendanceRepository attendanceRepository = mock(MeetingAttendanceRepository.class);
  private final MeetingTimeUtil timeUtil = mock(MeetingTimeUtil.class);
  private final MeetingAttendanceReportServiceImpl reportService = new MeetingAttendanceReportServiceImpl(
      attendanceRepository, mock(MeetingRecordingRepository.class), mock(MeetingTranscriptSegmentRepository.class),
      mock(MeetingNotesRepository.class), mock(MeetingPollRepository.class), timeUtil);

  @Test
  void groupsByUserAndCountsOpenAttendancesUntilNow() {
    when(timeUtil.now()).thenReturn(START.plusMinutes(60));
    UserEntity duc = user(1L, "Đức");
    UserEntity an = user(2L, "Ấn");
    UserEntity formula = user(3L, "=HYPERLINK(\"x\")");
    when(attendanceRepository.findAllBySessionId(44L)).thenReturn(List.of(
        row(duc, 0, 10), row(duc, 50, null), row(formula, 5, 15), row(an, 0, 20), row(an, 30, 40)));

    List<MeetingAttendanceResponseDto> attendance = reportService
        .buildAttendance(MeetingSessionEntity.builder().id(44L).startedAt(START).build());

    assertThat(attendance).extracting(MeetingAttendanceResponseDto::getUserId).containsExactly(3L, 2L, 1L);
    assertThat(attendance.get(1).getTotalSeconds()).isEqualTo(30 * 60);
    assertThat(attendance.get(1).getLastLeftAt()).isEqualTo(START.plusMinutes(40));
    assertThat(attendance.get(1).getJoinCount()).isEqualTo(2);
    assertThat(attendance.get(2).getTotalSeconds()).isEqualTo(20 * 60);
    assertThat(attendance.get(2).getLastLeftAt()).isNull();

    assertThat(new String(reportService.toCsv(attendance), StandardCharsets.UTF_8)).isEqualTo(String.join("\r\n",
        "\uFEFF\"STT\",\"Họ tên\",\"Email\",\"Vào lúc\",\"Rời lúc\",\"Tổng thời gian (phút)\",\"Số lần vào\"",
        "1,\"'=HYPERLINK(\"\"x\"\")\",\"3@t\",\"20/12/2026 19:05\",\"20/12/2026 19:15\",10,1",
        "2,\"Ấn\",\"2@t\",\"20/12/2026 19:00\",\"20/12/2026 19:40\",30,2",
        "3,\"Đức\",\"1@t\",\"20/12/2026 19:00\",\"\",20,2", ""));
  }

  private static UserEntity user(Long id, String name) {
    return UserEntity.builder().id(id).fullName(name).email(id + "@t").build();
  }

  private static MeetingAttendanceEntity row(UserEntity user, int joinedMinute, Integer leftMinute) {
    MeetingAttendanceEntity row = MeetingAttendanceEntity.builder().user(user)
        .joinedAt(START.plusMinutes(joinedMinute)).build();
    if (leftMinute != null) {
      row.close(START.plusMinutes(leftMinute));
    }
    return row;
  }
}
