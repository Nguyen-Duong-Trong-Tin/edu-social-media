package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;

import com.eduSocialMedia.configs.ModelMapperConfig;
import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingUpdateDto;
import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingNotificationService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.impls.MeetingDeletionServiceImpl;
import com.eduSocialMedia.services.impls.MeetingRoomStateServiceImpl;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingCodeUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import livekit.LivekitModels.ParticipantInfo;

@ExtendWith(MockitoExtension.class)
class ClientMeetingServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final String ROOM = CODE + "-k3x9q2";
  private static final String TIMEZONE = "Asia/Ho_Chi_Minh";

  private final UserEntity me = UserEntity.builder().id(3L).fullName("Nguyễn Văn A").build();
  private final GroupEntity group = GroupEntity.builder().id(5L).name("Toán 12A").slug("toan-12a").build();

  @Mock
  private MeetingRepository meetingRepository;
  @Mock
  private MeetingParticipantRepository meetingParticipantRepository;
  @Mock
  private MeetingSessionRepository meetingSessionRepository;
  @Mock
  private MeetingAdmissionRepository meetingAdmissionRepository;
  @Mock
  private MeetingRecordingRepository meetingRecordingRepository;
  @Mock
  private GroupRepository groupRepository;
  @Mock
  private UserRepository userRepository;
  @Mock
  private GroupMembershipUtil groupMembershipUtil;
  @Mock
  private MeetingAccessUtil meetingAccessUtil;
  @Mock
  private MeetingCodeUtil meetingCodeUtil;
  @Mock
  private LiveKitService liveKitService;

  @Mock
  private MeetingRoomControlService meetingRoomControlService;
  @Mock
  private MeetingNotificationService meetingNotificationService;
  @Mock
  private MeetingSessionLifecycleService meetingSessionLifecycleService;

  private ClientMeetingServiceImpl meetingService;

  @BeforeEach
  void setUp() {
    MeetingConverter converter = new MeetingConverter(new ModelMapperConfig().modelMapper(),
        "http://localhost:5173/");
    this.meetingService = new ClientMeetingServiceImpl(converter, meetingRepository, meetingParticipantRepository,
        meetingSessionRepository, meetingAdmissionRepository, meetingRecordingRepository, groupRepository,
        userRepository, groupMembershipUtil, meetingAccessUtil, meetingCodeUtil, liveKitService,
        new MeetingRoomStateServiceImpl(meetingSessionRepository, meetingRecordingRepository,
            mock(MeetingNotesRepository.class), liveKitService, new ObjectMapper()),
        meetingRoomControlService,
        new MeetingDeletionServiceImpl(meetingRepository, meetingSessionLifecycleService, meetingNotificationService),
        meetingNotificationService,
        new MeetingTimeUtil(TIMEZONE), mock(PlatformTransactionManager.class));

    lenient().when(meetingCodeUtil.generateUniqueCode()).thenReturn(CODE);
    lenient().when(meetingRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    lenient().when(groupRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(5L)).thenReturn(Optional.of(group));
  }

  @Test
  void createsAPersonalMeetingWithDefaults() {
    ResponseEntity<ResponseDto<MeetingResponseDto>> response = meetingService.create(new MeetingCreateDto(), me);

    assertThat(response.getStatusCode().value()).isEqualTo(201);
    MeetingResponseDto data = response.getBody().getData();
    assertThat(data.getTitle()).isEqualTo("Cuộc họp của Nguyễn Văn A");
    assertThat(data.getJoinUrl()).isEqualTo("http://localhost:5173/meet/" + CODE);
    assertThat(data.getAccessType()).isEqualTo(MeetingAccessTypeEnum.TRUSTED);
    assertThat(data.getHostMustJoinFirst()).isFalse();
    assertThat(data.getMuteOnEntry()).isFalse();
    assertThat(data.getGroupId()).isNull();
    assertThat(data.getHostId()).isEqualTo(3L);
    assertThat(data.getLive()).isFalse();
  }

  @Test
  void groupManagerCreatesAGroupMeeting() {
    lenient().when(groupMembershipUtil.isManager(5L, 3L)).thenReturn(true);

    MeetingResponseDto data = meetingService.create(MeetingCreateDto.builder().groupId(5L).build(), me).getBody()
        .getData();

    assertThat(data.getTitle()).isEqualTo("Họp nhóm Toán 12A");
    assertThat(data.getHostMustJoinFirst()).isTrue();
    assertThat(data.getGroupId()).isEqualTo(5L);
    assertThat(data.getGroupSlug()).isEqualTo("toan-12a");
  }

  @Test
  void explicitValuesWinOverDefaults() {
    lenient().when(groupMembershipUtil.isManager(5L, 3L)).thenReturn(true);

    MeetingResponseDto data = meetingService.create(MeetingCreateDto.builder().groupId(5L).title("Ôn tập")
        .hostMustJoinFirst(false).muteOnEntry(true).accessType(MeetingAccessTypeEnum.OPEN).build(), me).getBody()
        .getData();

    assertThat(data.getTitle()).isEqualTo("Ôn tập");
    assertThat(data.getHostMustJoinFirst()).isFalse();
    assertThat(data.getMuteOnEntry()).isTrue();
    assertThat(data.getAccessType()).isEqualTo(MeetingAccessTypeEnum.OPEN);
  }

  @Test
  void groupMemberCannotCreateAGroupMeeting() {
    ResponseEntity<ResponseDto<MeetingResponseDto>> response = meetingService
        .create(MeetingCreateDto.builder().groupId(5L).build(), me);

    assertThat(response.getStatusCode().value()).isEqualTo(403);
    assertThat(response.getBody().getErrors()).containsExactly("NOT_GROUP_MANAGER");
    verify(meetingRepository, never()).save(any());
  }

  @Test
  void unknownGroupIsNotFound() {
    assertThat(meetingService.create(MeetingCreateDto.builder().groupId(99L).build(), me).getStatusCode().value())
        .isEqualTo(404);
  }

  static Stream<Arguments> invalidSchedules() {
    LocalDateTime now = now();
    return Stream.of(
        Arguments.of(now.plusHours(1), null),
        Arguments.of(null, now.plusHours(1)),
        Arguments.of(now.plusHours(1), now.plusHours(1)),
        Arguments.of(now.plusHours(2), now.plusHours(1)),
        Arguments.of(now.minusMinutes(6), now.plusHours(1)));
  }

  @ParameterizedTest
  @MethodSource("invalidSchedules")
  void rejectsInvalidSchedules(LocalDateTime start, LocalDateTime end) {
    assertThat(meetingService.create(MeetingCreateDto.builder().scheduledStartAt(start).scheduledEndAt(end).build(),
        me).getStatusCode().value()).isEqualTo(400);
    verify(meetingRepository, never()).save(any());
  }

  @Test
  void acceptsAStartAFewMinutesAgo() {
    assertThat(meetingService.create(MeetingCreateDto.builder().scheduledStartAt(now().minusMinutes(4))
        .scheduledEndAt(now().plusHours(1)).build(), me).getStatusCode().value()).isEqualTo(201);
  }

  @Test
  void savesTheHostAndEachValidInviteeOnce() {
    lenient().when(userRepository.findAllById(List.of(7L, 8L, 9L))).thenReturn(List.of(
        UserEntity.builder().id(7L).build(), UserEntity.builder().id(8L).isDeleted(true).build()));

    meetingService.create(MeetingCreateDto.builder().inviteeIds(Arrays.asList(7L, 3L, null, 8L, 7L, 9L)).build(), me);

    ArgumentCaptor<MeetingParticipantEntity> saved = ArgumentCaptor.forClass(MeetingParticipantEntity.class);
    verify(meetingParticipantRepository, times(2)).save(saved.capture());
    assertThat(saved.getAllValues()).extracting(row -> row.getUser().getId() + ":" + row.getRole())
        .containsExactly("3:" + MeetingParticipantRoleEnum.HOST, "7:" + MeetingParticipantRoleEnum.INVITEE);
  }

  @Test
  void detailListsPeopleInTheCallWithoutTheRecorder() {
    givenMeeting(true);
    List<ParticipantInfo> people = Stream.concat(
        Stream.of(participant("EG_recorder", ""), participant("user-3", "{\"fullName\":\"A\",\"avatar\":null}"),
            participant("guest-1", "not json")),
        IntStream.range(10, 16).mapToObj(id -> participant("user-" + id, "{\"avatar\":\"x.png\"}"))).toList();
    lenient().when(liveKitService.listParticipants(ROOM)).thenReturn(people);

    MeetingDetailResponseDto data = meetingService.findByCode(CODE, me).getBody().getData();

    assertThat(data.getLive()).isTrue();
    assertThat(data.getAlreadyInCall()).isTrue();
    assertThat(data.getLiveParticipantCount()).isEqualTo(8);
    assertThat(data.getLiveParticipants()).hasSize(6);
    assertThat(data.getLiveParticipants()).extracting(p -> p.getUserId() + "|" + p.getFullName() + "|" + p.getAvatar())
        .startsWith("3|A|null", "null|name of guest-1|null", "10|name of user-10|x.png");
  }

  @Test
  void detailStillAnswersWhenLiveKitIsDown() {
    givenMeeting(true);
    lenient().when(liveKitService.listParticipants(ROOM)).thenThrow(new LiveKitException("down", null));

    ResponseEntity<ResponseDto<MeetingDetailResponseDto>> response = meetingService.findByCode(CODE, me);

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(response.getBody().getData().getLiveParticipants()).isEmpty();
    assertThat(response.getBody().getData().getAlreadyInCall()).isFalse();
  }

  @Test
  void detailDoesNotCallLiveKitWithoutASession() {
    givenMeeting(false);

    assertThat(meetingService.findByCode(CODE, me).getBody().getData().getLiveParticipantCount()).isZero();
    verifyNoInteractions(liveKitService);
  }

  @Test
  void updateNeedsHostRightsAndDeleteNeedsTheHost() {
    MeetingEntity meeting = givenMeeting(false);
    lenient().when(meetingAccessUtil.resolveRole(meeting, 3L)).thenReturn(MeetingRoleEnum.CO_HOST);

    assertThat(meetingService.update(CODE, new MeetingUpdateDto(), me).getBody().getErrors())
        .containsExactly("NOT_HOST");
    assertThat(meetingService.delete(CODE, me).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(meeting.getIsDeleted()).isFalse();
    verifyNoInteractions(meetingSessionLifecycleService);
  }

  @Test
  void deleteEndsTheCallFirst() {
    MeetingEntity meeting = givenMeeting(true);
    lenient().when(meetingAccessUtil.resolveRole(meeting, 3L)).thenReturn(MeetingRoleEnum.HOST);

    assertThat(meetingService.delete(CODE, me).getStatusCode().value()).isEqualTo(200);
    verify(meetingSessionLifecycleService).endActiveSession(meeting);
    assertThat(meeting.getIsDeleted()).isTrue();
  }

  @Test
  void updateChangesOnlyTheGivenFieldsAndAllowsAnUnchangedPastStart() {
    MeetingEntity meeting = givenMeeting(false);
    LocalDateTime start = now().minusHours(1);
    meeting.setScheduledStartAt(start);
    meeting.setScheduledEndAt(now());
    lenient().when(meetingAccessUtil.hasHostRights(meeting, 3L)).thenReturn(true);

    assertThat(meetingService.update(CODE, MeetingUpdateDto.builder().allowChat(false).scheduledStartAt(start)
        .scheduledEndAt(now().plusHours(1)).build(), me).getStatusCode().value()).isEqualTo(200);
    assertThat(meeting.getAllowChat()).isFalse();
    assertThat(meeting.getTitle()).isEqualTo("Cũ");
    assertThat(meeting.getAllowCamera()).isTrue();

    assertThat(meetingService.update(CODE, MeetingUpdateDto.builder().scheduledStartAt(start.minusHours(1))
        .scheduledEndAt(now()).build(), me).getStatusCode().value()).isEqualTo(400);
    assertThat(meetingService.update(CODE, MeetingUpdateDto.builder().title(" ").build(), me).getStatusCode()
        .value()).isEqualTo(400);
  }

  @Test
  void updateKeepsWhatAnotherHostHasJustChanged() {
    MeetingEntity stale = givenMeeting(false);
    lenient().when(meetingAccessUtil.hasHostRights(stale, 3L)).thenReturn(true);
    MeetingEntity current = MeetingEntity.builder().id(12L).code(CODE).title("Cũ").host(me).allowChat(false).build();
    when(meetingRepository.lockById(12L)).thenReturn(Optional.of(current));

    meetingService.update(CODE, MeetingUpdateDto.builder().allowScreenShare(false).build(), me);

    verify(meetingRepository).save(current);
    assertThat(current.getAllowChat()).isFalse();
    assertThat(current.getAllowScreenShare()).isFalse();
  }

  @Test
  void updateReachesTheRunningRoom() {
    MeetingEntity meeting = givenMeeting(true);
    lenient().when(meetingAccessUtil.hasHostRights(meeting, 3L)).thenReturn(true);

    meetingService.update(CODE, MeetingUpdateDto.builder().title("Mới").build(), me);
    verify(liveKitService).updateRoomMetadata(eq(ROOM), contains("Mới"));
    verifyNoInteractions(meetingRoomControlService);

    meetingService.update(CODE, MeetingUpdateDto.builder().allowMicrophone(false).build(), me);
    verify(meetingRoomControlService).applyPublishSettings(meeting, ROOM);
  }

  @Test
  void onlyTitleAndScheduleChangesAreSentToInvitees() {
    MeetingEntity meeting = givenMeeting(false);
    meeting.setReminderSentAt(now());
    lenient().when(meetingAccessUtil.hasHostRights(meeting, 3L)).thenReturn(true);

    meetingService.update(CODE, MeetingUpdateDto.builder().title("Cũ").allowChat(false).build(), me);
    verifyNoInteractions(meetingNotificationService);
    assertThat(meeting.getIcsSequence()).isZero();

    meetingService.update(CODE, MeetingUpdateDto.builder().title("Mới").build(), me);
    verify(meetingNotificationService).sendUpdate(meeting);
    assertThat(meeting.getIcsSequence()).isEqualTo(1);
    assertThat(meeting.getReminderSentAt()).isNotNull();

    meetingService.update(CODE, MeetingUpdateDto.builder().scheduledStartAt(now().plusDays(1))
        .scheduledEndAt(now().plusDays(2)).build(), me);
    assertThat(meeting.getIcsSequence()).isEqualTo(2);
    assertThat(meeting.getReminderSentAt()).isNull();
  }

  private MeetingEntity givenMeeting(boolean live) {
    MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).title("Cũ").host(me).build();
    lenient().when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    lenient().when(meetingRepository.lockById(12L)).thenReturn(Optional.of(meeting));
    lenient().when(meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(live
        ? Optional.of(MeetingSessionEntity.builder().id(44L).livekitRoom(ROOM).startedAt(now()).build())
        : Optional.empty());
    return meeting;
  }

  private static ParticipantInfo participant(String identity, String metadata) {
    return ParticipantInfo.newBuilder().setIdentity(identity).setName("name of " + identity).setMetadata(metadata)
        .build();
  }

  private static LocalDateTime now() {
    return LocalDateTime.now(ZoneId.of(TIMEZONE));
  }
}
