package com.eduSocialMedia.services.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;

import com.eduSocialMedia.events.MeetingGuestJoinedEvent;
import com.eduSocialMedia.events.MeetingParticipantJoinedEvent;
import com.eduSocialMedia.events.MeetingSessionEndedEvent;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;
import livekit.LivekitModels.Room;
import livekit.LivekitWebhook.WebhookEvent;

/**
 * Runs the webhook service with the real lifecycle service on repositories backed by a list.
 */
class MeetingWebhookServiceImplTest {
  private static final String ROOM = "abc-defg-hij-k3x9q2";
  // 2026-12-20T19:00:00 in Asia/Ho_Chi_Minh
  private static final long T0 = 1797768000L;
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingAttendanceRepository attendanceRepository = mock(MeetingAttendanceRepository.class);
  private final MeetingRecordingService recordingService = mock(MeetingRecordingService.class);
  private final MeetingBreakoutRoomRepository breakoutRoomRepository = mock(MeetingBreakoutRoomRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom(ROOM)
      .meeting(MeetingEntity.builder().id(12L).build()).startedAt(START).build();
  private final List<MeetingAttendanceEntity> rows = new ArrayList<>();

  private MeetingWebhookServiceImpl webhookService;

  @BeforeEach
  void setUp() {
    MeetingTimeUtil timeUtil = new MeetingTimeUtil("Asia/Ho_Chi_Minh");
    this.webhookService = new MeetingWebhookServiceImpl(sessionRepository, attendanceRepository, breakoutRoomRepository,
        userRepository,
        new MeetingSessionLifecycleServiceImpl(sessionRepository, attendanceRepository, mock(LiveKitService.class),
            timeUtil, eventPublisher, mock(PlatformTransactionManager.class)),
        recordingService,
        timeUtil, eventPublisher);

    lenient().when(sessionRepository.findByLivekitRoom(ROOM)).thenReturn(Optional.of(session));
    lenient().when(sessionRepository.markEnded(any(), any()))
        .thenAnswer(call -> session.getEndedAt() == null ? 1 : 0);
    lenient().when(userRepository.getReferenceById(any()))
        .thenAnswer(call -> UserEntity.builder().id(call.getArgument(0)).build());
    lenient().when(attendanceRepository.save(any())).thenAnswer(call -> {
      rows.add(call.getArgument(0));
      return call.getArgument(0);
    });
    lenient().when(attendanceRepository.findByParticipantSid(any())).thenAnswer(call -> rows.stream()
        .filter(row -> row.getParticipantSid().equals(call.getArgument(0))).findFirst());
    lenient().when(attendanceRepository.findAllBySessionIdAndLeftAtIsNull(44L))
        .thenAnswer(call -> rows.stream().filter(row -> row.getLeftAt() == null).toList());
  }

  @ParameterizedTest
  @ValueSource(ints = { 1, 2 })
  void recordsAttendanceAndEndsTheSessionHoweverOftenEventsAreSent(int deliveries) {
    List<WebhookEvent> events = List.of(
        event("participant_joined", "user-7", "PA_7", T0, T0 + 1),
        event("participant_joined", "user-8", "PA_8", T0 + 10, T0 + 10),
        event("participant_left", "user-7", "PA_7", T0, T0 + 90),
        event("room_finished", null, null, 0, T0 + 200));
    for (WebhookEvent event : events) {
      for (int i = 0; i < deliveries; i++) {
        webhookService.handle(event);
      }
    }

    assertThat(rows).extracting(row -> row.getUser().getId(), MeetingAttendanceEntity::getJoinedAt,
        MeetingAttendanceEntity::getLeftAt, MeetingAttendanceEntity::getDurationSeconds)
        .containsExactly(
            tuple(7L, START, START.plusSeconds(90), 90),
            tuple(8L, START.plusSeconds(10), START.plusSeconds(200), 190));
    assertThat(session.getEndedAt()).isEqualTo(START.plusSeconds(200));
    verify(eventPublisher, times(1)).publishEvent(new MeetingParticipantJoinedEvent(44L, 12L, 7L));
    verify(eventPublisher, times(1)).publishEvent(new MeetingParticipantJoinedEvent(44L, 12L, 8L));
    verify(eventPublisher, times(1)).publishEvent(new MeetingSessionEndedEvent(44L, 12L));
  }

  @Test
  void anEmptyMainRoomDoesNotEndASessionWithOpenBreakoutRooms() {
    when(breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(44L)).thenReturn(true);
    webhookService.handle(event("room_finished", null, null, 0, T0 + 200));
    assertThat(session.getEndedAt()).isNull();

    when(breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(44L)).thenReturn(false);
    webhookService.handle(event("room_finished", null, null, 0, T0 + 300));
    assertThat(session.getEndedAt()).isEqualTo(START.plusSeconds(300));
  }

  @Test
  void ignoresRoomsThatAreNotInTheDatabase() {
    for (String name : List.of("participant_joined", "participant_left", "room_finished", "room_started")) {
      webhookService.handle(event(name, "user-7", "PA_7", T0, T0).toBuilder()
          .setRoom(Room.newBuilder().setName("other")).build());
    }
    assertThat(rows).isEmpty();
    assertThat(session.getEndedAt()).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = { "guest-x", "EG_recorder", "user-x" })
  void ignoresParticipantsThatAreNotUsers(String identity) {
    webhookService.handle(event("participant_joined", identity, "PA_1", T0, T0));
    webhookService.handle(event("participant_left", identity, "PA_1", T0, T0));

    assertThat(rows).isEmpty();
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void guestsHaveNoAttendanceButAreCheckedOnTheWayIn() {
    webhookService.handle(event("participant_joined", "guest-3", "PA_1", T0, T0));
    webhookService.handle(event("participant_left", "guest-3", "PA_1", T0, T0));

    assertThat(rows).isEmpty();
    verify(eventPublisher).publishEvent(new MeetingGuestJoinedEvent(ROOM, 3L));
  }

  @Test
  void leftBeforeJoinedStillGivesOneClosedAttendance() {
    webhookService.handle(event("participant_left", "user-7", "PA_7", T0, T0 + 30));
    webhookService.handle(event("participant_joined", "user-7", "PA_7", T0, T0 + 1));

    assertThat(rows).singleElement().satisfies(row -> assertThat(row.getDurationSeconds()).isEqualTo(30));
  }

  @Test
  void readsNanosecondsAndNeverStoresANegativeDuration() {
    webhookService.handle(event("participant_joined", "user-7", "PA_7", 0, T0 * 1_000_000_000L));
    webhookService.handle(event("participant_left", "user-7", "PA_7", 0, T0 - 5));

    assertThat(rows).singleElement().satisfies(row -> {
      assertThat(row.getJoinedAt()).isEqualTo(START);
      assertThat(row.getLeftAt()).isEqualTo(START);
      assertThat(row.getDurationSeconds()).isZero();
    });
  }

  private static WebhookEvent event(String name, String identity, String sid, long joinedAt, long createdAt) {
    WebhookEvent.Builder event = WebhookEvent.newBuilder().setEvent(name).setCreatedAt(createdAt)
        .setRoom(Room.newBuilder().setName(ROOM));
    if (identity != null) {
      event.setParticipant(ParticipantInfo.newBuilder().setIdentity(identity).setSid(sid).setJoinedAt(joinedAt));
    }
    return event.build();
  }
}
