package com.eduSocialMedia.services.client.impls;

import static com.eduSocialMedia.enums.MeetingAdmissionStatusEnum.ADMITTED;
import static com.eduSocialMedia.enums.MeetingAdmissionStatusEnum.DENIED;
import static com.eduSocialMedia.enums.MeetingAdmissionStatusEnum.PENDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinRequestResponseDto;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.JoinRequestLimitUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class ClientMeetingJoinRequestServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingAdmissionRepository admissionRepository = mock(MeetingAdmissionRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = mock(MeetingTimeUtil.class);
  private final RealtimeService realtimeService = mock(RealtimeService.class);
  private final ClientMeetingJoinRequestServiceImpl service = new ClientMeetingJoinRequestServiceImpl(
      meetingRepository, sessionRepository, admissionRepository, accessUtil, timeUtil, new JoinRequestLimitUtil(),
      realtimeService);

  private final UserEntity host = UserEntity.builder().id(1L).fullName("Host").build();
  private final UserEntity stranger = UserEntity.builder().id(9L).fullName("Lạ").build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).meeting(meeting).build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(NOW);
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(meeting, 9L, session)).thenReturn(MeetingJoinModeEnum.ASK);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(accessUtil.findHostUserIds(meeting)).thenReturn(List.of(1L, 2L));
  }

  @Test
  void firstRequestCreatesAPendingAdmissionAndTellsTheHosts() {
    var response = service.create(CODE, stranger);

    assertThat(response.getBody().getData().getStatus()).isEqualTo(PENDING);
    ArgumentCaptor<MeetingAdmissionEntity> saved = ArgumentCaptor.forClass(MeetingAdmissionEntity.class);
    verify(admissionRepository).save(saved.capture());
    assertThat(saved.getValue().getStatus()).isEqualTo(PENDING);
    assertThat(saved.getValue().getRequestCount()).isEqualTo(1);
    assertThat(saved.getValue().getRequestedAt()).isEqualTo(NOW);
    verify(realtimeService).sendToUsers(eq(List.of(1L, 2L)), type("JOIN_REQUEST_CREATED"));
  }

  @Test
  void askingAgainReusesTheRowAndRemembersTheRefusal() {
    MeetingAdmissionEntity admission = givenAdmission(MeetingAdmissionEntity.builder().status(DENIED).requestCount(1)
        .requestedAt(NOW.minusMinutes(5)).resolvedAt(NOW.minusMinutes(4)));

    service.create(CODE, stranger);

    assertThat(admission.getStatus()).isEqualTo(PENDING);
    assertThat(admission.getRequestCount()).isEqualTo(2);
    assertThat(admission.getRequestedAt()).isEqualTo(NOW);
    assertThat(admission.getResolvedAt()).isNotNull();

    // Canceling goes back to the refusal instead of deleting it
    service.cancelMine(CODE, stranger);
    assertThat(admission.getStatus()).isEqualTo(DENIED);
    verify(admissionRepository, never()).delete(any());
  }

  @Test
  void cancelingAFirstRequestDeletesItButKeepsTheRateLimit() {
    service.create(CODE, stranger);
    MeetingAdmissionEntity admission = givenAdmission(MeetingAdmissionEntity.builder().status(PENDING)
        .requestCount(1));

    service.cancelMine(CODE, stranger);

    verify(admissionRepository).delete(admission);
    verify(realtimeService).sendToUsers(eq(List.of(1L, 2L)), type("JOIN_REQUEST_CANCELED"));
    assertError(service.create(CODE, stranger), 429, "TOO_MANY_REQUESTS");
    when(timeUtil.now()).thenReturn(NOW.plusSeconds(10));
    assertThat(service.create(CODE, stranger).getStatusCode().value()).isEqualTo(200);
  }

  @ParameterizedTest
  @CsvSource({ "DENIED, 403, ACCESS_DENIED", "WAIT_FOR_HOST, 409, MEETING_NOT_LIVE" })
  void refusesWhenAskingIsPointless(MeetingJoinModeEnum joinMode, int status, String error) {
    when(accessUtil.resolveJoinMode(meeting, 9L, session)).thenReturn(joinMode);

    assertError(service.create(CODE, stranger), status, error);
    verifyNoInteractions(realtimeService);
  }

  @Test
  void whoeverMayEnterDirectlyIsAdmittedWithoutARow() {
    when(accessUtil.resolveJoinMode(meeting, 9L, session)).thenReturn(MeetingJoinModeEnum.DIRECT);

    assertThat(service.create(CODE, stranger).getBody().getData().getStatus()).isEqualTo(ADMITTED);
    verify(admissionRepository, never()).save(any());
  }

  @Test
  void needsARunningSession() {
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.empty());

    assertError(service.create(CODE, stranger), 409, "MEETING_NOT_LIVE");
    assertError(service.approve(CODE, 9L, host), 409, "MEETING_NOT_LIVE");
    assertThat(service.findMine(CODE, stranger).getBody().getData()).isNull();
  }

  @Test
  void approvingTellsTheUserAndTheOtherHostsOnce() {
    MeetingAdmissionEntity admission = givenAdmission(MeetingAdmissionEntity.builder().status(PENDING)
        .requestCount(1));

    assertThat(service.approve(CODE, 9L, host).getBody().getData().getStatus()).isEqualTo(ADMITTED);
    assertThat(admission.getResolvedAt()).isEqualTo(NOW);
    assertThat(admission.getResolvedBy()).isSameAs(host);
    verify(realtimeService).sendToUser(eq(9L), type("JOIN_REQUEST_APPROVED"));
    verify(realtimeService).sendToUsers(eq(List.of(1L, 2L)), type("JOIN_REQUEST_RESOLVED"));

    // A second host is too late
    assertThat(service.deny(CODE, 9L, host).getStatusCode().value()).isEqualTo(404);
    assertThat(admission.getStatus()).isEqualTo(ADMITTED);
  }

  @Test
  void onlyHostsDecide() {
    assertError(service.approve(CODE, 9L, stranger), 403, "NOT_HOST");
    assertError(service.deny(CODE, 9L, stranger), 403, "NOT_HOST");
    assertThat(service.approveAll(CODE, stranger).getStatusCode().value()).isEqualTo(403);
    assertThat(service.findPending(CODE, stranger).getStatusCode().value()).isEqualTo(403);
  }

  private MeetingAdmissionEntity givenAdmission(MeetingAdmissionEntity.MeetingAdmissionEntityBuilder<?, ?> builder) {
    MeetingAdmissionEntity admission = builder.session(session).user(stranger).build();
    when(admissionRepository.lockBySessionIdAndUserId(44L, 9L)).thenReturn(Optional.of(admission));
    return admission;
  }

  private static RealtimeEventDto type(String type) {
    return argThat(event -> event != null && event.getType().equals(type));
  }

  private static void assertError(ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> response, int status,
      String error) {
    assertThat(response.getStatusCode().value()).isEqualTo(status);
    assertThat(response.getBody().getErrors()).containsExactly(error);
  }
}
