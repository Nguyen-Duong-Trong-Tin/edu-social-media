package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.dtos.meetings.MeetingStatsResponseDto;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingMessageRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository.RecordingTotals;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository.DailySessions;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.MeetingAttendanceReportService;
import com.eduSocialMedia.services.MeetingDeletionService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class AdminMeetingServiceImplTest {
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingRecordingRepository recordingRepository = mock(MeetingRecordingRepository.class);
  private final MeetingTimeUtil timeUtil = mock(MeetingTimeUtil.class);
  private final AdminMeetingServiceImpl service = new AdminMeetingServiceImpl(mock(MeetingConverter.class),
      mock(MeetingRepository.class), sessionRepository, mock(MeetingParticipantRepository.class),
      mock(MeetingAttendanceRepository.class), mock(MeetingMessageRepository.class), recordingRepository,
      mock(MeetingAttendanceReportService.class), mock(MeetingSessionLifecycleService.class),
      mock(MeetingDeletionService.class), timeUtil, mock(AuditLogService.class));

  @BeforeEach
  void setUp() {
    RecordingTotals totals = mock(RecordingTotals.class);
    when(recordingRepository.sumReady()).thenReturn(totals);
  }

  @Test
  void statsCoverThirtyDaysAndCountOnlyThisMonthsMinutes() {
    when(timeUtil.now()).thenReturn(LocalDateTime.of(2026, 12, 20, 19, 0));
    List<DailySessions> days = List.of(day(LocalDate.of(2026, 11, 30), 2, 600), day(LocalDate.of(2026, 12, 1), 1, 90),
        day(LocalDate.of(2026, 12, 20), 3, 100));
    when(sessionRepository.countByDay(any(), any())).thenReturn(days);

    MeetingStatsResponseDto stats = service.getStats().getBody().getData();

    assertThat(stats.getDaily()).hasSize(30);
    assertThat(stats.getDaily().getFirst()).isEqualTo(
        new MeetingStatsResponseDto.Day(LocalDate.of(2026, 11, 21), 0, 0));
    assertThat(stats.getDaily()).contains(new MeetingStatsResponseDto.Day(LocalDate.of(2026, 11, 30), 2, 10));
    assertThat(stats.getDaily().getLast()).isEqualTo(
        new MeetingStatsResponseDto.Day(LocalDate.of(2026, 12, 20), 3, 2));
    assertThat(stats.getSessionsToday()).isEqualTo(3);
    // 190 s together, not the sum of rounded days
    assertThat(stats.getMinutesThisMonth()).isEqualTo(3);
  }

  @Test
  void onThe31stTheFirstOfTheMonthStillCounts() {
    when(timeUtil.now()).thenReturn(LocalDateTime.of(2026, 12, 31, 8, 0));
    List<DailySessions> days = List.of(day(LocalDate.of(2026, 12, 1), 1, 120));
    when(sessionRepository.countByDay(any(), any())).thenReturn(days);

    MeetingStatsResponseDto stats = service.getStats().getBody().getData();

    verify(sessionRepository).countByDay(LocalDate.of(2026, 12, 1).atStartOfDay(),
        LocalDateTime.of(2026, 12, 31, 8, 0));
    assertThat(stats.getMinutesThisMonth()).isEqualTo(2);
    assertThat(stats.getDaily()).hasSize(30).allMatch(day -> day.sessions() == 0);
  }

  private static DailySessions day(LocalDate date, int sessions, long seconds) {
    DailySessions day = mock(DailySessions.class);
    when(day.getDay()).thenReturn(date);
    when(day.getSessions()).thenReturn(sessions);
    when(day.getSeconds()).thenReturn(seconds);
    return day;
  }
}
