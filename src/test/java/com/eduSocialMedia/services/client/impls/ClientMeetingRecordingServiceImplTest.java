package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.converters.MeetingRecordingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitEgress.EgressInfo;

/**
 * Runs with the real MeetingArchiveAccessUtil: who may view what is the point of half of these tests.
 */
class ClientMeetingRecordingServiceImplTest {
  private static final String CODE = "abc-defg-hij";

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingRecordingRepository recordingRepository = mock(MeetingRecordingRepository.class);
  private final MeetingAttendanceRepository attendanceRepository = mock(MeetingAttendanceRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final GroupMembershipUtil groupMembershipUtil = mock(GroupMembershipUtil.class);
  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final MeetingRecordingService recordingService = mock(MeetingRecordingService.class);
  private final MeetingRoomStateService roomStateService = mock(MeetingRoomStateService.class);
  private final ClientMeetingRecordingServiceImpl service = new ClientMeetingRecordingServiceImpl(meetingRepository,
      sessionRepository, recordingRepository, new MeetingRecordingConverter(), accessUtil,
      new MeetingArchiveAccessUtil(accessUtil, groupMembershipUtil, attendanceRepository),
      new MeetingTimeUtil("Asia/Ho_Chi_Minh"), liveKitService, recordingService, roomStateService);

  private final UserEntity host = UserEntity.builder().id(1L).fullName("Cô Ánh").build();
  private final UserEntity guest = UserEntity.builder().id(2L).build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).title("Họp").host(host)
      .isDeleted(false).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom("room").build();
  private final MeetingRecordingEntity recording = recording(5L, 44L);

  @BeforeEach
  void setUp() {
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(accessUtil.isTrusted(meeting, 1L)).thenReturn(true);
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(recordingRepository.findByIdAndIsDeletedFalse(5L)).thenReturn(Optional.of(recording));
    when(recordingRepository.findAllByMeetingIdAndIsDeletedFalseOrderByCreatedAtDescIdDesc(12L))
        .thenReturn(List.of(recording(6L, 45L), recording));
    when(recordingRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    when(recordingRepository.addAudio(any(), any(), any())).thenReturn(1);
    when(liveKitService.startRoomCompositeMp4(any(), any())).thenReturn(egress("EG_V"));
    when(liveKitService.startRoomCompositeAudio(any(), any())).thenReturn(egress("EG_A"));
  }

  @Test
  void startsBothFilesAndTellsTheRoom() {
    ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> response = service.start(CODE, host);

    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getBody().getData().getStatus()).isEqualTo(MeetingRecordingStatusEnum.STARTING);
    assertThat(response.getBody().getData().getHasAudio()).isTrue();
    verify(liveKitService).startRoomCompositeMp4(any(), matches("recordings/abc-defg-hij/44/\\d{8}-\\d{6}\\.mp4"));
    verify(liveKitService).startRoomCompositeAudio(any(), matches("recordings/abc-defg-hij/44/\\d{8}-\\d{6}\\.ogg"));
    verify(roomStateService).pushRoomMetadata(meeting);
  }

  @Test
  void keepsTheVideoWhenTheSoundFileCannotStart() {
    when(liveKitService.startRoomCompositeAudio(any(), any())).thenThrow(new LiveKitException("busy"));

    assertThat(service.start(CODE, host).getBody().getData().getHasAudio()).isFalse();
  }

  @Test
  void startIsRefusedToOthersOutsideACallAndWhileRecording() {
    assertThat(service.start(CODE, guest).getBody().getErrors()).containsExactly("NOT_HOST");

    when(recordingRepository.findFirstBySessionIdAndStatusIn(any(), any())).thenReturn(Optional.of(recording));
    assertThat(service.start(CODE, host).getBody().getErrors()).containsExactly("ALREADY_RECORDING");

    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.empty());
    assertThat(service.start(CODE, host).getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");
    verify(liveKitService, never()).startRoomCompositeMp4(any(), any());
  }

  @Test
  void theSecondOfTwoHostsStartingTogetherStopsItsOwnFile() {
    when(recordingRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("active"));

    assertThat(service.start(CODE, host).getBody().getErrors()).containsExactly("ALREADY_RECORDING");
    verify(liveKitService).stopEgress("EG_V");
    verify(liveKitService, never()).startRoomCompositeAudio(any(), any());
  }

  @Test
  void theSoundFileIsNotLeftRunningWhenTheRecordingWasStoppedMeanwhile() {
    when(recordingRepository.addAudio(any(), any(), any())).thenReturn(0);

    assertThat(service.start(CODE, host).getBody().getData().getHasAudio()).isFalse();
    verify(liveKitService).stopEgress("EG_A");
  }

  @Test
  void aRoomThatCannotBeToldDoesNotHideThatRecordingStarted() {
    doThrow(new LiveKitException("down")).when(roomStateService).pushRoomMetadata(meeting);

    assertThat(service.start(CODE, host).getStatusCode().value()).isEqualTo(201);
  }

  @Test
  void stopsTheRunningRecordingOnly() {
    assertThat(service.stop(CODE, host).getBody().getErrors()).containsExactly("NOT_RECORDING");

    when(recordingRepository.findRunning(44L)).thenReturn(Optional.of(recording));
    assertThat(service.stop(CODE, host).getStatusCode().value()).isEqualTo(200);
    verify(liveKitService).stopEgress("EG_5");
    verify(recordingRepository).markStopped(any(), any());
  }

  @Test
  void peopleWhoAttendedAPersonalMeetingOnlySeeTheirSessions() {
    assertThat(service.find(CODE, null, guest).getBody().getErrors()).containsExactly("ACCESS_DENIED");

    when(attendanceRepository.findSessionIds(12L, 2L)).thenReturn(Set.of(45L));
    assertThat(service.find(CODE, null, guest).getBody().getData())
        .extracting(MeetingRecordingResponseDto::getId).containsExactly(6L);
    assertThat(service.find(CODE, 44L, guest).getStatusCode().value()).isEqualTo(403);
    assertThat(service.getPlaybackUrl(5L, false, guest).getStatusCode().value()).isEqualTo(403);
    assertThat(service.find(CODE, 44L, host).getBody().getData()).hasSize(1);
  }

  @Test
  void onlyMembersSeeTheRecordingsOfAGroupMeeting() {
    meeting.setGroup(GroupEntity.builder().id(9L).build());
    when(attendanceRepository.findSessionIds(12L, 2L)).thenReturn(Set.of(44L));
    when(accessUtil.isTrusted(meeting, 2L)).thenReturn(true);
    assertThat(service.find(CODE, null, guest).getStatusCode().value()).isEqualTo(403);

    when(groupMembershipUtil.isMember(9L, 2L)).thenReturn(true);
    assertThat(service.find(CODE, null, guest).getBody().getData()).hasSize(2);
  }

  @Test
  void anUnfinishedRecordingCanNeitherBePlayedNorDeleted() {
    recording.setStatus(MeetingRecordingStatusEnum.RECORDING);

    assertThat(service.getPlaybackUrl(5L, false, host).getBody().getErrors())
        .containsExactly("RECORDING_NOT_READY");
    assertThat(service.delete(5L, host).getBody().getErrors()).containsExactly("RECORDING_NOT_READY");
    verify(recordingService, never()).delete(any());
  }

  @Test
  void onlyHostsDelete() {
    assertThat(service.delete(5L, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.delete(5L, host).getStatusCode().value()).isEqualTo(200);
    verify(recordingService).delete(recording);

    meeting.setIsDeleted(true);
    assertThat(service.delete(5L, host).getStatusCode().value()).isEqualTo(404);
  }

  private MeetingRecordingEntity recording(Long id, Long sessionId) {
    return MeetingRecordingEntity.builder().id(id).meeting(meeting)
        .session(MeetingSessionEntity.builder().id(sessionId).build()).egressId("EG_" + id)
        .status(MeetingRecordingStatusEnum.READY).storageKey("a.mp4").build();
  }

  private static EgressInfo egress(String id) {
    return EgressInfo.newBuilder().setEgressId(id).build();
  }
}
