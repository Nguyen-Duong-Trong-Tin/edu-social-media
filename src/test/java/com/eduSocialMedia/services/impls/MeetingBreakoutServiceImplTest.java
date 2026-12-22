package com.eduSocialMedia.services.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutAssignmentEntity;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutRoomEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.Room;

class MeetingBreakoutServiceImplTest {
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingBreakoutRoomRepository repository = mock(MeetingBreakoutRoomRepository.class);
  private final MeetingSessionLifecycleService lifecycleService = mock(MeetingSessionLifecycleService.class);
  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final RealtimeService realtimeService = mock(RealtimeService.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final TaskScheduler taskScheduler = mock(TaskScheduler.class);
  private final MeetingBreakoutServiceImpl service = new MeetingBreakoutServiceImpl(repository, lifecycleService,
      liveKitService, realtimeService, accessUtil, timeUtil, taskScheduler);

  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code("abc-defg-hij").build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom("main")
      .meeting(meeting).build();
  private final MeetingBreakoutRoomEntity room = MeetingBreakoutRoomEntity.builder().id(3L).name("Phòng 1")
      .livekitRoom("main-br1").session(session).build();

  @BeforeEach
  void setUp() {
    room.getAssignments().add(MeetingBreakoutAssignmentEntity.builder().breakoutRoom(room)
        .user(UserEntity.builder().id(2L).build()).build());
    when(timeUtil.now()).thenReturn(NOW);
    when(accessUtil.findHostUserIds(meeting)).thenReturn(List.of(1L));
    when(repository.findAllByClosedAtIsNull()).thenReturn(List.of(room));
    when(repository.findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(44L)).thenReturn(List.of(room));
    when(repository.startClosing(eq(44L), any())).thenReturn(1);
    when(liveKitService.listRooms()).thenReturn(List.of(Room.newBuilder().setName("main-br1").build()));
  }

  @Test
  void closesRoomsWhoseTimeIsUp() {
    service.closeDue();
    verify(repository, never()).startClosing(any(), any());

    room.setEndsAt(NOW);
    service.closeDue();
    verify(repository).startClosing(44L, NOW.plusSeconds(60));
    verify(realtimeService).sendToUsers(eq(Set.of(1L, 2L)), any());
    verify(liveKitService, never()).deleteRoom(any());
  }

  @Test
  void closingTwiceTellsPeopleOnce() {
    when(repository.startClosing(eq(44L), any())).thenReturn(0);
    assertThat(service.close(meeting, session)).isFalse();
    verifyNoInteractions(realtimeService);
  }

  @Test
  void deletesRoomsOnceTheMinuteToGoBackIsOver() {
    room.setClosesAt(NOW.plusSeconds(1));
    service.closeDue();
    verify(liveKitService, never()).deleteRoom(any());

    room.setClosesAt(NOW);
    service.closeDue();
    verify(liveKitService).deleteRoom("main-br1");
    verify(repository).markClosed(3L, NOW);
  }

  @Test
  void aRoomThatCouldNotBeDeletedStaysOpenForTheNextRun() {
    doThrow(new LiveKitException("down")).when(liveKitService).deleteRoom("main-br1");
    service.deleteAll(44L);
    verify(repository, never()).markClosed(any(), any());
  }

  @Test
  void endsTheSessionWhenEverybodyHasLeft() {
    service.closeDue();
    verify(lifecycleService, never()).endSession(any(), any());

    when(liveKitService.listRooms()).thenReturn(List.of());
    service.closeDue();
    verify(lifecycleService).endSession(session, NOW);
  }

  @Test
  void deletesTheRoomsOfEndedSessions() {
    session.setEndedAt(NOW);
    service.closeDue();
    verify(liveKitService).deleteRoom("main-br1");
    verify(lifecycleService, never()).endSession(any(), any());
  }
}
