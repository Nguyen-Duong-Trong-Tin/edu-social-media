package com.eduSocialMedia.jobs;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.Room;

class MeetingReconcileJobTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingSessionLifecycleService lifecycleService = mock(MeetingSessionLifecycleService.class);
  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final MeetingTimeUtil timeUtil = mock(MeetingTimeUtil.class);
  private final MeetingRecordingService recordingService = mock(MeetingRecordingService.class);
  private final MeetingBreakoutRoomRepository breakoutRoomRepository = mock(MeetingBreakoutRoomRepository.class);
  private final MeetingReconcileJob job = new MeetingReconcileJob(sessionRepository, breakoutRoomRepository,
      lifecycleService, recordingService, liveKitService, timeUtil);

  private final MeetingSessionEntity alive = session("alive", 10);
  private final MeetingSessionEntity gone = session("gone", 10);
  private final MeetingSessionEntity young = session("young", 1);

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(NOW);
    when(sessionRepository.findAllByEndedAtIsNull()).thenReturn(List.of(alive, gone, young));
  }

  @Test
  void endsOnlyOldSessionsWhoseRoomIsGone() {
    when(liveKitService.listRooms()).thenReturn(List.of(Room.newBuilder().setName("alive").build()));

    job.run();

    verify(lifecycleService).endSession(gone, NOW);
    verify(lifecycleService, never()).endSession(alive, NOW);
    verify(lifecycleService, never()).endSession(young, NOW);
    verify(lifecycleService).closeLeftoverAttendances();
    verify(recordingService).refreshUnfinished();
  }

  @Test
  void keepsSessionsWhoseBreakoutRoomsAreOpen() {
    gone.setId(5L);
    when(liveKitService.listRooms()).thenReturn(List.of());
    when(breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(5L)).thenReturn(true);

    job.run();

    verify(lifecycleService, never()).endSession(gone, NOW);
    verify(lifecycleService).endSession(alive, NOW);
  }

  @Test
  void endsNothingWhenLiveKitIsDown() {
    when(liveKitService.listRooms()).thenThrow(new LiveKitException("down"));

    job.run();

    verify(lifecycleService, never()).endSession(any(), any());
  }

  private static MeetingSessionEntity session(String room, int ageMinutes) {
    return MeetingSessionEntity.builder().livekitRoom(room).startedAt(NOW.minusMinutes(ageMinutes)).build();
  }
}
