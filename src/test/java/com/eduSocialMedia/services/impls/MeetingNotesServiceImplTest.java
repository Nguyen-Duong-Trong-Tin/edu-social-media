package com.eduSocialMedia.services.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;

import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingNotesSourceEnum;
import com.eduSocialMedia.enums.MeetingNotesStatusEnum;
import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.exceptions.GeminiException;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingTranscriptSegmentRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingNotesEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.MeetingTranscriptSegmentEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.GeminiService;
import com.eduSocialMedia.services.MailService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.StorageService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingMailUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class MeetingNotesServiceImplTest {
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 19, 0);
  private static final LocalDateTime END = START.plusMinutes(30);

  private final MeetingNotesRepository notesRepository = mock(MeetingNotesRepository.class);
  private final MeetingTranscriptSegmentRepository segmentRepository = mock(MeetingTranscriptSegmentRepository.class);
  private final MeetingRecordingRepository recordingRepository = mock(MeetingRecordingRepository.class);
  private final GeminiService geminiService = mock(GeminiService.class);
  private final StorageService storageService = mock(StorageService.class);
  private final MailService mailService = mock(MailService.class);
  private final RealtimeService realtimeService = mock(RealtimeService.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final TaskScheduler taskScheduler = mock(TaskScheduler.class);
  private final MeetingNotesServiceImpl service = new MeetingNotesServiceImpl(notesRepository, segmentRepository,
      recordingRepository, geminiService, storageService, mailService, realtimeService, accessUtil,
      new MeetingMailUtil(mock(MeetingConverter.class), timeUtil), timeUtil, taskScheduler, Runnable::run);

  private final UserEntity host = UserEntity.builder().id(1L).fullName("Cô Ánh").email("anh@example.com").build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code("abc-defg-hij").title("Toán <10A1>")
      .host(host).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).meeting(meeting)
      .startedAt(START).endedAt(END).build();
  private final MeetingNotesEntity notes = MeetingNotesEntity.builder().id(7L).session(session)
      .status(MeetingNotesStatusEnum.PENDING).build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(END.plusMinutes(1));
    when(notesRepository.findDueSessionIds(any())).thenReturn(List.of(44L));
    when(notesRepository.findBySessionId(44L)).thenReturn(Optional.of(notes));
    when(notesRepository.claim(7L)).thenReturn(1);
    when(accessUtil.findHostUserIds(meeting)).thenReturn(List.of(1L, 3L));
    when(geminiService.isConfigured()).thenReturn(true);
    when(geminiService.getModel()).thenReturn("gemini-test");
  }

  @Test
  void makesNotesFromTheTranscriptAndTellsTheHosts() {
    say("a".repeat(150), "b".repeat(50));
    when(geminiService.generateText(any())).thenReturn("## Tóm tắt\nĐã học **phân số**");

    service.resumeUnfinished();

    ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
    verify(geminiService).generateText(prompt.capture());
    assertThat(prompt.getValue()).contains("Toán <10A1>", "19:00 20/12/2026", "[19:00:01] Cô Ánh: aaa",
        "## Việc cần làm");
    assertThat(notes.getStatus()).isEqualTo(MeetingNotesStatusEnum.READY);
    assertThat(notes.getSource()).isEqualTo(MeetingNotesSourceEnum.TRANSCRIPT);
    assertThat(notes.getModel()).isEqualTo("gemini-test");
    ArgumentCaptor<RealtimeEventDto> event = ArgumentCaptor.forClass(RealtimeEventDto.class);
    verify(realtimeService).sendToUsers(eq(List.of(1L, 3L)), event.capture());
    assertThat(event.getValue().getType()).isEqualTo("NOTES_READY");
    verify(mailService).sendHtml(eq("anh@example.com"), eq("Ghi chú cuộc họp: Toán <10A1>"),
        contains("Đã học <strong>phân số</strong>"), isNull(), isNull());
    verifyNoInteractions(recordingRepository);
  }

  @Test
  void usesTheSoundOfTheLongestRecordingWhenLittleWasSaid() {
    say("a".repeat(199));
    byte[] audio = { 1, 2 };
    when(recordingRepository.findAllBySessionIdAndIsDeletedFalse(44L)).thenReturn(List.of(
        recording(MeetingRecordingStatusEnum.READY, "short.ogg", 10),
        recording(MeetingRecordingStatusEnum.READY, "long.ogg", 600),
        recording(MeetingRecordingStatusEnum.FAILED, "broken.ogg", 900)));
    when(storageService.exists(any())).thenReturn(true);
    when(storageService.read("long.ogg")).thenReturn(audio);
    when(geminiService.generateFromAudio(any(), eq(audio), eq("audio/ogg"))).thenReturn("Ghi chú");

    service.resumeUnfinished();

    assertThat(notes.getSource()).isEqualTo(MeetingNotesSourceEnum.AUDIO);
    assertThat(notes.getContentMarkdown()).isEqualTo("Ghi chú");
  }

  @Test
  void waitsForARecordingThatIsNotFinishedButNotForever() {
    record(MeetingRecordingStatusEnum.RECORDING, "a.ogg", null);
    service.resumeUnfinished();
    // The video is ready, its sound is still on the way
    record(MeetingRecordingStatusEnum.READY, "a.ogg", 60);
    service.resumeUnfinished();
    verify(notesRepository, never()).claim(anyLong());

    when(timeUtil.now()).thenReturn(END.plusMinutes(16));
    service.resumeUnfinished();
    assertFailed(MeetingNotesServiceImpl.NO_DATA);
  }

  @Test
  void failsWithAReason() {
    service.resumeUnfinished();
    assertFailed(MeetingNotesServiceImpl.NO_DATA);

    notes.setStatus(MeetingNotesStatusEnum.PENDING);
    notes.setContentMarkdown("Bản cũ");
    say("a".repeat(200));
    when(geminiService.generateText(any())).thenThrow(new GeminiException("503 overloaded"));
    service.resumeUnfinished();
    assertFailed(MeetingNotesServiceImpl.GEMINI_FAILED);
    assertThat(notes.getContentMarkdown()).isEqualTo("Bản cũ");
    verifyNoInteractions(mailService, realtimeService);
  }

  @Test
  void sendsNothingToGeminiAboutADeletedMeeting() {
    say("a".repeat(200));
    meeting.setIsDeleted(true);
    service.resumeUnfinished();
    assertThat(notes.getStatus()).isEqualTo(MeetingNotesStatusEnum.FAILED);
    verify(geminiService, never()).generateText(any());
  }

  @Test
  void onlyOneCallerMakesTheNotes() {
    say("a".repeat(200));
    when(notesRepository.claim(7L)).thenReturn(0);
    service.resumeUnfinished();
    verify(geminiService, never()).generateText(any());
  }

  @Test
  void waitsForTheLastWordsOfTheTranscript() {
    Instant expected = timeUtil.atZone(END.plusSeconds(20)).toInstant();
    service.schedule(session);
    verify(taskScheduler).schedule(any(Runnable.class), eq(expected));
  }

  private void assertFailed(String error) {
    assertThat(notes.getStatus()).isEqualTo(MeetingNotesStatusEnum.FAILED);
    assertThat(notes.getError()).isEqualTo(error);
  }

  private void say(String... texts) {
    when(segmentRepository.findAllBySessionIdOrderBySpokenAtAscIdAsc(44L)).thenReturn(List.of(texts).stream()
        .map(text -> MeetingTranscriptSegmentEntity.builder().user(host).text(text).spokenAt(START.plusSeconds(1))
            .build())
        .toList());
  }

  private void record(MeetingRecordingStatusEnum status, String audioKey, Integer seconds) {
    when(recordingRepository.findAllBySessionIdAndIsDeletedFalse(44L))
        .thenReturn(List.of(recording(status, audioKey, seconds)));
  }

  private static MeetingRecordingEntity recording(MeetingRecordingStatusEnum status, String audioKey,
      Integer seconds) {
    return MeetingRecordingEntity.builder().status(status).audioStorageKey(audioKey).durationSeconds(seconds).build();
  }
}
