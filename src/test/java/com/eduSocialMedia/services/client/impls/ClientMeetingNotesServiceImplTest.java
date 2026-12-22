package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.eduSocialMedia.enums.MeetingNotesStatusEnum;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingNotesEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.GeminiService;
import com.eduSocialMedia.services.MeetingNotesService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class ClientMeetingNotesServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingNotesRepository notesRepository = mock(MeetingNotesRepository.class);
  private final MeetingAttendanceRepository attendanceRepository = mock(MeetingAttendanceRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final MeetingNotesService notesService = mock(MeetingNotesService.class);
  private final MeetingRoomStateService roomStateService = mock(MeetingRoomStateService.class);
  private final GeminiService geminiService = mock(GeminiService.class);
  private final ClientMeetingNotesServiceImpl service = new ClientMeetingNotesServiceImpl(meetingRepository,
      sessionRepository, notesRepository, accessUtil,
      new MeetingArchiveAccessUtil(accessUtil, mock(GroupMembershipUtil.class), attendanceRepository), timeUtil,
      notesService, roomStateService, geminiService);

  private final UserEntity host = UserEntity.builder().id(1L).build();
  private final UserEntity guest = UserEntity.builder().id(2L).build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).build();
  private final MeetingNotesEntity notes = MeetingNotesEntity.builder().id(7L).session(session)
      .status(MeetingNotesStatusEnum.PENDING).build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(NOW);
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(sessionRepository.findByIdAndMeetingId(44L, 12L)).thenReturn(Optional.of(session));
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(geminiService.isConfigured()).thenReturn(true);
    when(notesRepository.saveAndFlush(any())).thenReturn(notes);
  }

  @Test
  void hostsHaveNotesMadeOfTheRunningSession() {
    assertThat(service.enable(CODE, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    verifyNoInteractions(notesRepository);

    assertThat(service.enable(CODE, host).getStatusCode().value()).isEqualTo(200);
    verify(notesRepository).saveAndFlush(any());
    verify(sessionRepository).startTranscript(44L, NOW);
    verify(roomStateService).pushRoomMetadata(meeting);
  }

  @Test
  void refusesWithoutAnApiKeyOrARunningSession() {
    when(geminiService.isConfigured()).thenReturn(false);
    assertThat(service.enable(CODE, host).getBody().getErrors()).containsExactly("AI_NOT_CONFIGURED");
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.empty());
    assertThat(service.enable(CODE, host).getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");
    verify(sessionRepository, never()).startTranscript(any(), any());
  }

  @Test
  void onlyHostsAndAttendeesSeeTheNotes() {
    assertThat(service.findOne(CODE, 44L, guest).getBody().getErrors()).containsExactly("ACCESS_DENIED");
    when(attendanceRepository.existsBySessionIdAndUserId(44L, 2L)).thenReturn(true);
    assertThat(service.findOne(CODE, 44L, guest).getBody().getData()).isNull();
    when(notesRepository.findBySessionId(44L)).thenReturn(Optional.of(notes));
    assertThat(service.findOne(CODE, 44L, guest).getBody().getData().getStatus())
        .isEqualTo(MeetingNotesStatusEnum.PENDING);
  }

  @Test
  void hostsMakeTheNotesOfAnEndedSessionAgain() {
    when(notesRepository.findBySessionId(44L)).thenReturn(Optional.of(notes));
    assertThat(service.generate(CODE, 44L, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.generate(CODE, 44L, host).getBody().getErrors()).containsExactly("SESSION_NOT_ENDED");

    session.setEndedAt(NOW);
    assertThat(service.generate(CODE, 44L, host).getStatusCode().value()).isEqualTo(200);
    verify(notesRepository).restart(7L);
    verify(notesService).schedule(session);
  }
}
