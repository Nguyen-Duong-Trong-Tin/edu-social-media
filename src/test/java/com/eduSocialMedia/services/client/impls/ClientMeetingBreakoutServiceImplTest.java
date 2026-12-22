package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.TaskScheduler;

import com.eduSocialMedia.dtos.meetings.BreakoutRoomResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomResponseDto.Member;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomsCreateDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutAssignmentEntity;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutRoomEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingBreakoutService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingActivityLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;

class ClientMeetingBreakoutServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingBreakoutRoomRepository breakoutRepository = mock(MeetingBreakoutRoomRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final RealtimeService realtimeService = mock(RealtimeService.class);
  private final TaskScheduler taskScheduler = mock(TaskScheduler.class);
  private final ClientMeetingBreakoutServiceImpl service = new ClientMeetingBreakoutServiceImpl(
      new LiveMeetingAccessUtil(meetingRepository, sessionRepository, accessUtil), breakoutRepository, userRepository,
      mock(MeetingBreakoutService.class), mock(MeetingRoomStateService.class), liveKitService, realtimeService,
      accessUtil, new MeetingActivityLimitUtil(), timeUtil, taskScheduler);

  private final UserEntity host = user(1L);
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom("main")
      .startedAt(NOW).build();
  private final MeetingBreakoutRoomEntity room = MeetingBreakoutRoomEntity.builder().id(3L).name("Phòng 1")
      .livekitRoom("main-br1").build();

  @BeforeEach
  void setUp() {
    room.getAssignments().add(MeetingBreakoutAssignmentEntity.builder().breakoutRoom(room).user(user(2L)).build());
    when(timeUtil.now()).thenReturn(NOW);
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(eq(meeting), any(), eq(session))).thenReturn(MeetingJoinModeEnum.DIRECT);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(accessUtil.findHostUserIds(meeting)).thenReturn(List.of(1L));
    when(accessUtil.resolveRole(eq(meeting), any())).thenReturn(MeetingRoleEnum.PARTICIPANT);
    when(liveKitService.listParticipants("main")).thenReturn(LongStream.rangeClosed(1, 8)
        .mapToObj(id -> ParticipantInfo.newBuilder().setIdentity(id == 8 ? "guest-8" : "user-" + id).build())
        .toList());
    when(userRepository.findAllById(any())).thenAnswer(call -> StreamSupport
        .stream(call.<Iterable<Long>>getArgument(0).spliterator(), false).map(id -> user(id)).toList());
    when(breakoutRepository.findByIdAndSessionIdAndClosedAtIsNull(3L, 44L)).thenReturn(Optional.of(room));
    when(breakoutRepository.findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(44L)).thenReturn(List.of(room));
  }

  @Test
  void shufflesEverybodyButHostsAndGuestsEvenly() {
    List<BreakoutRoomResponseDto> rooms = service.shuffle(CODE, 4, host).getBody().getData();

    assertThat(rooms).extracting(suggestion -> suggestion.getMembers().size()).containsExactly(2, 2, 1, 1);
    assertThat(rooms.stream().flatMap(suggestion -> suggestion.getMembers().stream()).map(Member::userId))
        .containsExactlyInAnyOrder(2L, 3L, 4L, 5L, 6L, 7L);
    verify(breakoutRepository, never()).saveAll(any());
  }

  @Test
  void opensRoomsForPeopleInTheMainRoomOnly() {
    when(breakoutRepository.countBySessionId(44L)).thenReturn(2);
    var response = service.open(CODE, rooms(List.of(2L, 99L), List.of(3L)), host);

    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getBody().getData()).extracting(created -> created.getMembers().size())
        .containsExactly(1, 1);
    assertThat(response.getBody().getData().getFirst().getEndsAt()).isEqualTo(NOW.plusMinutes(5));
    verify(breakoutRepository).saveAll(argThat(saved -> StreamSupport
        .stream(saved.spliterator(), false).map(MeetingBreakoutRoomEntity::getLivekitRoom).toList()
        .equals(List.of("main-br3", "main-br4"))));
    verify(realtimeService).sendToUsers(eq(List.of(2L)), any());
    verify(realtimeService).sendToUsers(eq(List.of(3L)), any());
  }

  @Test
  void refusesToOpenThem() {
    assertThat(service.open(CODE, rooms(List.of(2L), List.of(2L)), host).getStatusCode().value()).isEqualTo(400);
    assertThat(service.open(CODE, rooms(List.of(2L)), user(2L)).getBody().getErrors()).containsExactly("NOT_HOST");
    when(breakoutRepository.saveAll(anyList())).thenThrow(new DataIntegrityViolationException("unique"));
    assertThat(service.open(CODE, rooms(List.of(2L)), host).getBody().getErrors())
        .containsExactly("BREAKOUTS_ALREADY_OPEN");
    when(breakoutRepository.existsBySessionIdAndClosedAtIsNull(44L)).thenReturn(true);
    assertThat(service.open(CODE, rooms(List.of(2L)), host).getBody().getErrors())
        .containsExactly("BREAKOUTS_ALREADY_OPEN");
    verify(realtimeService, never()).sendToUsers(any(), any());
  }

  @Test
  void onlyHostsAndAssignedPeopleEnter() {
    assertThat(service.join(CODE, 3L, user(3L)).getBody().getErrors()).containsExactly("NOT_ASSIGNED");
    assertThat(service.join(CODE, 4L, user(2L)).getStatusCode().value()).isEqualTo(404);
    verify(liveKitService, never()).ensureRoom(any(), any());

    assertThat(service.join(CODE, 3L, user(2L)).getBody().getData().getRoomName()).isEqualTo("main-br1");
    assertThat(service.join(CODE, 3L, host).getStatusCode().value()).isEqualTo(200);

    room.setClosesAt(NOW.plusSeconds(60));
    assertThat(service.join(CODE, 3L, user(2L)).getBody().getErrors()).containsExactly("BREAKOUT_CLOSING");
  }

  @Test
  void assignedPeopleAskHostsForHelp() {
    assertThat(service.askForHelp(CODE, user(3L)).getBody().getErrors()).containsExactly("NOT_ASSIGNED");
    assertThat(service.askForHelp(CODE, user(2L)).getStatusCode().value()).isEqualTo(200);
    verify(realtimeService).sendToUsers(eq(List.of(1L)), any());
  }

  @SafeVarargs
  private static BreakoutRoomsCreateDto rooms(List<Long>... userIds) {
    return BreakoutRoomsCreateDto.builder().durationMinutes(5)
        .rooms(Arrays.stream(userIds)
            .map(ids -> BreakoutRoomsCreateDto.Room.builder().name(" Nhóm ").userIds(ids).build()).toList())
        .build();
  }

  private static UserEntity user(Long id) {
    return UserEntity.builder().id(id).fullName("U" + id).build();
  }
}
