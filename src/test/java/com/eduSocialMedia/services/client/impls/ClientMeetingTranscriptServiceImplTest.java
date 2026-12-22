package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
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
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentsCreateDto.Segment;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.MeetingTranscriptSegmentRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.MeetingTranscriptSegmentEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.MeetingTranscriptLimitUtil;

class ClientMeetingTranscriptServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 19, 0);
  private static final LocalDateTime NOW = START.plusMinutes(10);

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingAttendanceRepository attendanceRepository = mock(MeetingAttendanceRepository.class);
  private final MeetingTranscriptSegmentRepository segmentRepository = mock(MeetingTranscriptSegmentRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final MeetingRoomStateService roomStateService = mock(MeetingRoomStateService.class);
  private final ClientMeetingTranscriptServiceImpl service = new ClientMeetingTranscriptServiceImpl(
      meetingRepository, sessionRepository, attendanceRepository, segmentRepository, accessUtil,
      new MeetingArchiveAccessUtil(accessUtil, mock(GroupMembershipUtil.class), attendanceRepository), timeUtil,
      new MeetingTranscriptLimitUtil(), roomStateService);

  private final UserEntity host = UserEntity.builder().id(1L).fullName("Cô Ánh").build();
  private final UserEntity guest = UserEntity.builder().id(2L).fullName("Đức").build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).startedAt(START)
      .transcriptStartedAt(START).build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(NOW);
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(sessionRepository.findFirstByMeetingIdOrderByStartedAtDescIdDesc(12L)).thenReturn(Optional.of(session));
    when(sessionRepository.findByIdAndMeetingId(44L, 12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(eq(meeting), any(), eq(session))).thenReturn(MeetingJoinModeEnum.DIRECT);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
  }

  @Test
  void anyoneTurnsCaptionsOnButOnlyHostsOff() {
    assertThat(service.setCaptions(CODE, true, guest).getStatusCode().value()).isEqualTo(200);
    verify(sessionRepository).setCaptionsActive(44L, true);
    verify(roomStateService).pushRoomMetadata(meeting);

    assertThat(service.setCaptions(CODE, false, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    verify(sessionRepository, never()).setCaptionsActive(44L, false);
    assertThat(service.setCaptions(CODE, false, host).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  void onlyHostsStartAndStopTheTranscript() {
    assertThat(service.start(CODE, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.stop(CODE, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    service.start(CODE, host);
    verify(sessionRepository).startTranscript(44L, NOW);
    service.stop(CODE, host);
    verify(sessionRepository).stopTranscript(44L, NOW);
  }

  @Test
  void savesOneLinePerSegmentWithinTheTimeOfTheSession() {
    List<MeetingTranscriptSegmentEntity> saved = save(segment(" xin\nchào\0 ", NOW.minusMinutes(1)),
        segment("đồng hồ chậm", START.minusDays(1)), segment("đồng hồ nhanh", NOW.plusHours(2)));

    assertThat(saved).extracting(MeetingTranscriptSegmentEntity::getText)
        .containsExactly("xin chào", "đồng hồ chậm", "đồng hồ nhanh");
    assertThat(saved).extracting(MeetingTranscriptSegmentEntity::getSpokenAt)
        .containsExactly(NOW.minusMinutes(1), START, NOW);
    assertThat(saved).allMatch(segment -> segment.getUser() == guest && segment.getSession() == session);
  }

  @ParameterizedTest
  @CsvSource({ "14, 200", "15, 409" })
  void acceptsTheLastWordsShortlyAfterTheTranscriptStopped(int secondsAgo, int status) {
    session.setTranscriptStoppedAt(NOW.minusSeconds(secondsAgo));

    assertThat(service.addSegments(CODE, List.of(segment("a", NOW)), guest).getStatusCode().value())
        .isEqualTo(status);
  }

  @Test
  void acceptsTheLastWordsOfAttendeesShortlyAfterTheSessionEnded() {
    session.setEndedAt(NOW.minusSeconds(5));
    assertThat(add(guest).getBody().getErrors()).containsExactly("NOT_IN_MEETING");

    when(attendanceRepository.existsBySessionIdAndUserId(44L, 2L)).thenReturn(true);
    assertThat(save(segment("a", NOW)).getFirst().getSpokenAt()).isEqualTo(session.getEndedAt());

    session.setEndedAt(NOW.minusSeconds(15));
    assertThat(add(guest).getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");
  }

  @Test
  void refusesSegmentsWhenTheTranscriptWasNeverOnOrFromOutsiders() {
    session.setTranscriptStartedAt(null);
    assertThat(add(guest).getBody().getErrors()).containsExactly("TRANSCRIPT_NOT_ACTIVE");
    when(accessUtil.resolveJoinMode(meeting, 2L, session)).thenReturn(MeetingJoinModeEnum.ASK);
    assertThat(add(guest).getBody().getErrors()).containsExactly("NOT_IN_MEETING");
    verifyNoInteractions(segmentRepository);
  }

  @Test
  void limitsHowOftenAUserSends() {
    for (int i = 0; i < 10; i++) {
      assertThat(add(guest).getStatusCode().value()).isEqualTo(200);
    }
    assertThat(add(guest).getStatusCode().value()).isEqualTo(429);
    assertThat(add(host).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  void attendeesAndHostsExportTheTranscript() {
    when(segmentRepository.findAllBySessionIdOrderBySpokenAtAscIdAsc(44L)).thenReturn(List.of(
        MeetingTranscriptSegmentEntity.builder().user(host).text("Chào cả lớp").spokenAt(START.plusSeconds(5)).build(),
        MeetingTranscriptSegmentEntity.builder().user(guest).text("Em chào cô").spokenAt(START.plusSeconds(9)).build()));

    assertThat(service.export(CODE, 44L, guest).getStatusCode().value()).isEqualTo(403);
    when(attendanceRepository.existsBySessionIdAndUserId(44L, 2L)).thenReturn(true);
    ResponseEntity<?> response = service.export(CODE, 44L, guest);

    assertThat(new String((byte[]) response.getBody(), StandardCharsets.UTF_8))
        .isEqualTo("[19:00:05] Cô Ánh: Chào cả lớp\r\n[19:00:09] Đức: Em chào cô\r\n");
    assertThat(response.getHeaders().getContentDisposition().getFilename())
        .isEqualTo("ban-chep-loi-abc-defg-hij-20261220-1900.txt");
    assertThat(service.find(CODE, 44L, host).getBody().getData()).hasSize(2);
  }

  private ResponseEntity<ResponseDto<Object>> add(UserEntity user) {
    return service.addSegments(CODE, List.of(segment("a", NOW)), user);
  }

  @SuppressWarnings("unchecked")
  private List<MeetingTranscriptSegmentEntity> save(Segment... segments) {
    assertThat(service.addSegments(CODE, List.of(segments), guest).getStatusCode().value()).isEqualTo(200);
    ArgumentCaptor<List<MeetingTranscriptSegmentEntity>> saved = ArgumentCaptor.forClass(List.class);
    verify(segmentRepository).saveAll(saved.capture());
    return saved.getValue();
  }

  private Segment segment(String text, LocalDateTime spokenAt) {
    return Segment.builder().text(text).lang("vi-VN").spokenAt(timeUtil.atZone(spokenAt).toInstant().toEpochMilli())
        .build();
  }
}
