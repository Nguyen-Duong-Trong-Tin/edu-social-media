package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;

import com.eduSocialMedia.converters.MeetingRecordingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingMessageRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingRoomDataService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.MeetingSessionWriter;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.JoinRequestLimitUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingChatLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitEgress.EgressInfo;
import livekit.LivekitModels.ParticipantInfo;

/**
 * Role x access type x action in a running group meeting, through the real services and the real access rules.
 */
class MeetingPermissionMatrixTest {
  private static final String CODE = "abc-defg-hij";
  private static final Long GROUP_ID = 5L;

  private enum Caller {
    HOST, CO_HOST, TEACHER, MEMBER, INVITEE, STRANGER;

    UserEntity user() {
      return UserEntity.builder().id(ordinal() + 1L).fullName(name()).build();
    }
  }

  private final MeetingRepository meetings = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessions = mock(MeetingSessionRepository.class);
  private final MeetingParticipantRepository participants = mock(MeetingParticipantRepository.class);
  private final MeetingAdmissionRepository admissions = mock(MeetingAdmissionRepository.class);
  private final MeetingMessageRepository messages = mock(MeetingMessageRepository.class);
  private final MeetingRecordingRepository recordings = mock(MeetingRecordingRepository.class);
  private final UserRepository users = mock(UserRepository.class);
  private final GroupMembershipUtil groups = mock(GroupMembershipUtil.class);
  private final LiveKitService liveKit = mock(LiveKitService.class);
  private final MeetingRoomStateService roomState = mock(MeetingRoomStateService.class);
  private final MeetingTimeUtil time = new MeetingTimeUtil("Asia/Ho_Chi_Minh");
  private final MeetingAccessUtil access = new MeetingAccessUtil(participants, admissions, groups);

  private final ClientMeetingJoinServiceImpl joinService = new ClientMeetingJoinServiceImpl(meetings, sessions,
      mock(MeetingBreakoutRoomRepository.class), access, time, mock(MeetingSessionWriter.class),
      mock(MeetingSessionLifecycleService.class), roomState, liveKit);
  private final ClientMeetingJoinRequestServiceImpl joinRequestService = new ClientMeetingJoinRequestServiceImpl(
      meetings, sessions, admissions, access, time, new JoinRequestLimitUtil(), mock(RealtimeService.class));
  private final ClientMeetingHostServiceImpl hostService = new ClientMeetingHostServiceImpl(meetings, sessions,
      participants, admissions, users, groups, access, time, liveKit, roomState,
      mock(MeetingRoomControlService.class), mock(PlatformTransactionManager.class));
  private final ClientMeetingMessageServiceImpl messageService = new ClientMeetingMessageServiceImpl(meetings,
      sessions, messages, access, new MeetingChatLimitUtil(), time, mock(MeetingRoomDataService.class));
  private final ClientMeetingRecordingServiceImpl recordingService = new ClientMeetingRecordingServiceImpl(meetings,
      sessions, recordings, new MeetingRecordingConverter(), access, mock(MeetingArchiveAccessUtil.class), time,
      liveKit, mock(MeetingRecordingService.class), roomState);

  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).title("Họp")
      .host(Caller.HOST.user()).group(GroupEntity.builder().id(GROUP_ID).build()).hostMustJoinFirst(false)
      .allowChat(true).allowCamera(true).allowMicrophone(true).allowScreenShare(true).isDeleted(false).build();

  @BeforeEach
  void setUp() {
    when(meetings.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessions.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(MeetingSessionEntity.builder()
        .id(44L).livekitRoom("room").startedAt(LocalDateTime.of(2026, 12, 20, 19, 0)).build()));
    when(participants.existsByMeetingIdAndUserIdAndRoleIn(12L, id(Caller.CO_HOST),
        List.of(MeetingParticipantRoleEnum.CO_HOST))).thenReturn(true);
    when(participants.existsByMeetingIdAndUserIdAndRoleIn(12L, id(Caller.INVITEE),
        List.of(MeetingParticipantRoleEnum.INVITEE))).thenReturn(true);
    when(groups.isManager(GROUP_ID, id(Caller.TEACHER))).thenReturn(true);
    when(groups.isMember(GROUP_ID, id(Caller.TEACHER))).thenReturn(true);
    when(groups.isMember(GROUP_ID, id(Caller.MEMBER))).thenReturn(true);
    when(users.getReferenceById(any())).thenReturn(Caller.MEMBER.user());
    when(messages.save(any())).thenAnswer(call -> call.getArgument(0));
    when(recordings.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    when(liveKit.roomExists("room")).thenReturn(true);
    when(liveKit.createJoinToken(any(), any(), any(), any(), any())).thenReturn("jwt");
    when(liveKit.getParticipant(any(), any())).thenReturn(Optional.of(ParticipantInfo.getDefaultInstance()));
    when(liveKit.startRoomCompositeMp4(any(), any())).thenReturn(EgressInfo.newBuilder().setEgressId("V").build());
    when(liveKit.startRoomCompositeAudio(any(), any())).thenReturn(EgressInfo.newBuilder().setEgressId("A").build());
  }

  /** Join and ask answer 200, or 403 with the code. Ask answers ADMITTED to people who need not ask. */
  @ParameterizedTest
  @CsvSource({
      // caller, access type, join, ask, chat
      "HOST,     OPEN,       200,           ADMITTED,      201",
      "CO_HOST,  OPEN,       200,           ADMITTED,      201",
      "TEACHER,  OPEN,       200,           ADMITTED,      201",
      "MEMBER,   OPEN,       200,           ADMITTED,      201",
      "INVITEE,  OPEN,       200,           ADMITTED,      201",
      "STRANGER, OPEN,       200,           ADMITTED,      201",
      "HOST,     TRUSTED,    200,           ADMITTED,      201",
      "CO_HOST,  TRUSTED,    200,           ADMITTED,      201",
      "TEACHER,  TRUSTED,    200,           ADMITTED,      201",
      "MEMBER,   TRUSTED,    200,           ADMITTED,      201",
      "INVITEE,  TRUSTED,    200,           ADMITTED,      201",
      "STRANGER, TRUSTED,    ASK_TO_JOIN,   PENDING,       NOT_IN_MEETING",
      "HOST,     RESTRICTED, 200,           ADMITTED,      201",
      "CO_HOST,  RESTRICTED, 200,           ADMITTED,      201",
      "TEACHER,  RESTRICTED, 200,           ADMITTED,      201",
      "MEMBER,   RESTRICTED, 200,           ADMITTED,      201",
      "INVITEE,  RESTRICTED, 200,           ADMITTED,      201",
      "STRANGER, RESTRICTED, ACCESS_DENIED, ACCESS_DENIED, NOT_IN_MEETING",
  })
  void entering(Caller caller, MeetingAccessTypeEnum accessType, String join, String ask, String chat) {
    meeting.setAccessType(accessType);
    UserEntity me = caller.user();

    assertThat(outcome(joinService.join(CODE, me))).isEqualTo(join);
    assertThat(outcome(messageService.create(CODE, "chào", me))).isEqualTo(chat);
    var asked = joinRequestService.create(CODE, me);
    assertThat(asked.getStatusCode().value() == 200 ? asked.getBody().getData().getStatus().name() : outcome(asked))
        .isEqualTo(ask);
  }

  @ParameterizedTest
  @CsvSource({
      "HOST, true", "CO_HOST, true", "TEACHER, true", "MEMBER, false", "INVITEE, false", "STRANGER, false" })
  void hostActionsDoNotDependOnTheAccessType(Caller caller, boolean allowed) {
    UserEntity me = caller.user();
    for (MeetingAccessTypeEnum accessType : MeetingAccessTypeEnum.values()) {
      meeting.setAccessType(accessType);
      String expected = allowed ? "200" : "NOT_HOST";

      assertThat(outcome(hostService.mute(CODE, id(Caller.MEMBER), null, me))).isEqualTo(expected);
      assertThat(outcome(hostService.muteAll(CODE, me))).isEqualTo(expected);
      assertThat(outcome(hostService.remove(CODE, id(Caller.MEMBER), me))).isEqualTo(expected);
      assertThat(outcome(hostService.lowerAllHands(CODE, me))).isEqualTo(expected);
      assertThat(outcome(joinRequestService.findPending(CODE, me))).isEqualTo(expected);
      assertThat(outcome(recordingService.start(CODE, me))).isEqualTo(allowed ? "201" : "NOT_HOST");
      // Nobody removes the host, and only the host chooses co-hosts
      assertThat(outcome(hostService.remove(CODE, id(Caller.HOST), me))).isEqualTo("NOT_HOST");
      if (caller != Caller.HOST) {
        assertThat(outcome(hostService.addCoHost(CODE, id(Caller.MEMBER), me))).isEqualTo("NOT_HOST");
      }
    }
  }

  @ParameterizedTest
  @EnumSource(Caller.class)
  void aClosedChatIsForHostsOnly(Caller caller) {
    meeting.setAccessType(MeetingAccessTypeEnum.OPEN);
    meeting.setAllowChat(false);

    assertThat(outcome(messageService.create(CODE, "chào", caller.user())))
        .isEqualTo(caller.ordinal() <= Caller.TEACHER.ordinal() ? "201" : "CHAT_DISABLED");
  }

  private static Long id(Caller caller) {
    return caller.user().getId();
  }

  private static String outcome(ResponseEntity<? extends ResponseDto<?>> response) {
    List<?> errors = response.getBody().getErrors();
    return errors == null || errors.isEmpty() ? String.valueOf(response.getStatusCode().value())
        : String.valueOf(errors.getFirst());
  }
}
