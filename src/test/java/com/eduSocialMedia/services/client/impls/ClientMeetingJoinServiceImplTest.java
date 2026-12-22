package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.MeetingSessionWriter;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@ExtendWith(MockitoExtension.class)
class ClientMeetingJoinServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final UserEntity me = UserEntity.builder().id(7L).fullName("B").build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).host(me).build();

  @Mock
  private MeetingRepository meetingRepository;
  @Mock
  private MeetingSessionRepository meetingSessionRepository;
  @Mock
  private MeetingBreakoutRoomRepository breakoutRoomRepository;
  @Mock
  private MeetingAccessUtil meetingAccessUtil;
  @Mock
  private MeetingTimeUtil meetingTimeUtil;
  @Mock
  private MeetingSessionWriter meetingSessionWriter;
  @Mock
  private MeetingSessionLifecycleService meetingSessionLifecycleService;
  @Mock
  private MeetingRoomStateService meetingRoomStateService;
  @Mock
  private LiveKitService liveKitService;
  @InjectMocks
  private ClientMeetingJoinServiceImpl joinService;

  @BeforeEach
  void setUp() {
    lenient().when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    lenient().when(meetingTimeUtil.now()).thenReturn(NOW);
    lenient().when(meetingAccessUtil.resolveRole(meeting, 7L)).thenReturn(MeetingRoleEnum.PARTICIPANT);
    lenient().when(meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.PARTICIPANT))
        .thenReturn(List.of("camera"));
    lenient().when(meetingRoomStateService.buildRoomMetadata(any(), any())).thenReturn("{room}");
    lenient().when(meetingRoomStateService.buildParticipantMetadata(me, MeetingRoleEnum.PARTICIPANT, null))
        .thenReturn("{me}");
    lenient().when(liveKitService.createJoinToken(any(), any(), any(), any(), any())).thenReturn("jwt");
  }

  @ParameterizedTest
  @CsvSource({ "ASK, ASK_TO_JOIN", "WAIT_FOR_HOST, WAIT_FOR_HOST", "DENIED, ACCESS_DENIED" })
  void refusesWithTheCodeOfTheJoinMode(MeetingJoinModeEnum joinMode, String code) {
    lenient().when(meetingAccessUtil.resolveJoinMode(meeting, 7L, null)).thenReturn(joinMode);

    ResponseEntity<ResponseDto<MeetingJoinResponseDto>> response = joinService.join(CODE, me);

    assertThat(response.getStatusCode().value()).isEqualTo(403);
    assertThat(response.getBody().getErrors()).containsExactly(code);
    verify(meetingSessionWriter, never()).createSession(any(), any());
    verify(liveKitService, never()).createJoinToken(any(), any(), any(), any(), any());
  }

  @Test
  void startsASessionWhenNoneIsRunning() {
    lenient().when(meetingAccessUtil.resolveJoinMode(meeting, 7L, null)).thenReturn(MeetingJoinModeEnum.DIRECT);
    lenient().when(meetingSessionWriter.createSession(meeting, me)).thenReturn(session(50L, "new", NOW));

    MeetingJoinResponseDto data = joinService.join(CODE, me).getBody().getData();

    assertThat(data.getSessionId()).isEqualTo(50L);
    assertThat(data.getIdentity()).isEqualTo("user-7");
    verify(liveKitService).ensureRoom("new", "{room}");
    verify(liveKitService).createJoinToken("new", "user-7", "B", "{me}", List.of("camera"));
  }

  @ParameterizedTest
  @CsvSource({ "true, 3600, false", "false, 29, false", "false, 31, true" })
  void replacesOnlyAnOldSessionWhoseRoomIsGone(boolean roomExists, int ageSeconds, boolean replaced) {
    MeetingSessionEntity running = session(44L, "old", NOW.minusSeconds(ageSeconds));
    lenient().when(meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L))
        .thenReturn(Optional.of(running));
    lenient().when(liveKitService.roomExists("old")).thenReturn(roomExists);
    lenient().when(meetingAccessUtil.resolveJoinMode(any(), any(), any())).thenReturn(MeetingJoinModeEnum.DIRECT);
    lenient().when(meetingSessionWriter.createSession(meeting, me)).thenReturn(session(50L, "new", NOW));

    MeetingJoinResponseDto data = joinService.join(CODE, me).getBody().getData();

    assertThat(data.getRoomName()).isEqualTo(replaced ? "new" : "old");
    verify(meetingSessionLifecycleService, replaced ? times(1) : never()).endSession(running, NOW);
  }

  @Test
  void endNeedsHostRightsAndARunningSession() {
    assertThat(joinService.end(CODE, me).getBody().getErrors()).containsExactly("NOT_HOST");

    lenient().when(meetingAccessUtil.hasHostRights(meeting, 7L)).thenReturn(true);
    ResponseEntity<ResponseDto<Object>> response = joinService.end(CODE, me);
    assertThat(response.getStatusCode().value()).isEqualTo(409);
    assertThat(response.getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");

    lenient().when(meetingSessionLifecycleService.endActiveSession(meeting)).thenReturn(true);
    assertThat(joinService.end(CODE, me).getStatusCode().value()).isEqualTo(200);
  }

  private static MeetingSessionEntity session(Long id, String room, LocalDateTime startedAt) {
    return MeetingSessionEntity.builder().id(id).livekitRoom(room).startedAt(startedAt).build();
  }
}
