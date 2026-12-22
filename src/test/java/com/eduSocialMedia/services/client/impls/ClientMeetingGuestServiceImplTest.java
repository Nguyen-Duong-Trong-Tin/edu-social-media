package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import com.eduSocialMedia.dtos.meetings.GuestAdmissionResponseDto;
import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingGuestRequestRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingGuestRequestEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.GuestRequestLimitUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;

class ClientMeetingGuestServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final String IP = "1.1.1.1";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingGuestRequestRepository guestRepository = mock(MeetingGuestRequestRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final RealtimeService realtimeService = mock(RealtimeService.class);
  private final ClientMeetingGuestServiceImpl service = new ClientMeetingGuestServiceImpl(meetingRepository,
      sessionRepository, guestRepository, new LiveMeetingAccessUtil(meetingRepository, sessionRepository, accessUtil),
      accessUtil, new GuestRequestLimitUtil(), timeUtil, mock(MeetingRoomStateService.class),
      mock(MeetingRoomControlService.class), liveKitService, realtimeService);

  private final UserEntity host = UserEntity.builder().id(1L).fullName("Host").build();
  private final UserEntity member = UserEntity.builder().id(2L).build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).title("Họp").host(host)
      .accessType(MeetingAccessTypeEnum.TRUSTED).allowGuests(true).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom("room")
      .meeting(meeting).startedAt(NOW).build();
  private final MeetingGuestRequestEntity request = MeetingGuestRequestEntity.builder().id(5L).guestKey("key")
      .displayName("Khách").session(session).status(MeetingAdmissionStatusEnum.PENDING).build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(NOW);
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(eq(meeting), any(), eq(session))).thenReturn(MeetingJoinModeEnum.DIRECT);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(accessUtil.findHostUserIds(meeting)).thenReturn(List.of(1L));
    when(guestRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    when(guestRepository.findByGuestKey("key")).thenReturn(Optional.of(request));
    when(guestRepository.findByIdAndSessionId(5L, 44L)).thenReturn(Optional.of(request));
    when(guestRepository.resolve(any(), any(), any(), any(), any())).thenReturn(1);
    when(liveKitService.createJoinToken(any(), any(), any(), any(), any())).thenReturn("token");
  }

  @Test
  void guestsAskWithASecretKey() {
    GuestAdmissionResponseDto first = service.create(CODE, "  An\u202e ", IP).getBody().getData();
    GuestAdmissionResponseDto second = service.create(CODE, "An", IP).getBody().getData();

    assertThat(first.getStatus()).isEqualTo(MeetingAdmissionStatusEnum.PENDING);
    assertThat(first.getGuestKey()).hasSize(64).isNotEqualTo(second.getGuestKey());
    assertThat(first.getToken()).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = { "A", " A ", "\u200b\u200b\u200b", "123456789012345678901234567890123456789012345678901" })
  void refusesBadNames(String name) {
    assertThat(service.create(CODE, name, IP).getStatusCode().value()).isEqualTo(400);
    verify(guestRepository, never()).save(any());
  }

  @Test
  void refusesGuestsWhereTheyAreNotAllowed() {
    meeting.setAccessType(MeetingAccessTypeEnum.RESTRICTED);
    assertThat(service.create(CODE, "An", IP).getBody().getErrors()).containsExactly("GUESTS_NOT_ALLOWED");
    assertThat(service.findPublicInfo(CODE).getBody().getData().getAllowGuests()).isFalse();
    assertThat(service.findPublicInfo(CODE).getBody().getData().getTitle()).isNull();

    meeting.setAccessType(MeetingAccessTypeEnum.OPEN);
    assertThat(service.findPublicInfo(CODE).getBody().getData().getTitle()).isEqualTo("Họp");
    meeting.setAllowGuests(false);
    assertThat(service.create(CODE, "An", IP).getBody().getErrors()).containsExactly("GUESTS_NOT_ALLOWED");
    meeting.setAllowGuests(true);
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.empty());
    assertThat(service.create(CODE, "An", IP).getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");
    verifyNoInteractions(realtimeService);
  }

  @Test
  void limitsRequestsOfOneAddress() {
    for (int i = 0; i < 5; i++) {
      assertThat(service.create(CODE, "An", IP).getStatusCode().value()).isEqualTo(201);
    }
    assertThat(service.create(CODE, "An", IP).getStatusCode().value()).isEqualTo(429);
  }

  @Test
  void onlyAdmittedGuestsGetAToken() {
    for (MeetingAdmissionStatusEnum status : MeetingAdmissionStatusEnum.values()) {
      request.setStatus(status);
      GuestAdmissionResponseDto mine = service.findMine(CODE, "key").getBody().getData();
      assertThat(mine.getStatus()).isEqualTo(status);
      assertThat(mine.getToken()).isEqualTo(status == MeetingAdmissionStatusEnum.ADMITTED ? "token" : null);
    }

    request.setStatus(MeetingAdmissionStatusEnum.ADMITTED);
    assertThat(service.findMine(CODE, "key").getBody().getData().getIdentity()).isEqualTo("guest-5");
    assertThat(service.findMine("xyz-defg-hij", "key").getStatusCode().value()).isEqualTo(404);
    assertThat(service.findMine(CODE, "other").getStatusCode().value()).isEqualTo(404);
    session.setEndedAt(NOW);
    assertThat(service.findMine(CODE, "key").getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");
  }

  @Test
  void onlyHostsDecideAndOnlyOnce() {
    assertThat(service.findPending(CODE, member).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.approve(CODE, 5L, member).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.remove(CODE, 5L, member).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.approve(CODE, 6L, host).getStatusCode().value()).isEqualTo(404);
    assertThat(service.approve(CODE, 5L, host).getBody().getData().getStatus())
        .isEqualTo(MeetingAdmissionStatusEnum.ADMITTED);
    when(guestRepository.resolve(any(), any(), any(), any(), any())).thenReturn(0);
    assertThat(service.deny(CODE, 5L, host).getStatusCode().value()).isEqualTo(404);
  }

  @Test
  void removalIsSavedBeforeTheGuestIsDisconnected() {
    assertThat(service.remove(CODE, 5L, host).getBody().getErrors()).containsExactly("PARTICIPANT_NOT_IN_ROOM");

    when(liveKitService.getParticipant("room", "guest-5"))
        .thenReturn(Optional.of(ParticipantInfo.newBuilder().setIdentity("guest-5").build()));
    assertThat(service.remove(CODE, 5L, host).getStatusCode().value()).isEqualTo(200);
    InOrder order = inOrder(guestRepository, liveKitService);
    order.verify(guestRepository).resolve(5L, MeetingAdmissionStatusEnum.ADMITTED,
        MeetingAdmissionStatusEnum.REMOVED, host, NOW);
    order.verify(liveKitService).removeParticipant("room", "guest-5");
  }
}
