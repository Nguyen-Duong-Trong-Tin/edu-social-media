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
import org.mockito.ArgumentCaptor;

import com.eduSocialMedia.dtos.meetings.MeetingPollCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollResponseDto.Option;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingPollStatusEnum;
import com.eduSocialMedia.repositories.MeetingPollRepository;
import com.eduSocialMedia.repositories.MeetingPollRepository.OptionVotes;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingPollEntity;
import com.eduSocialMedia.repositories.entities.MeetingPollOptionEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomDataService;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingActivityLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.StateVersionUtil;

class ClientMeetingPollServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingPollRepository pollRepository = mock(MeetingPollRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final MeetingRoomDataService roomDataService = mock(MeetingRoomDataService.class);
  private final ClientMeetingPollServiceImpl service = new ClientMeetingPollServiceImpl(
      new LiveMeetingAccessUtil(meetingRepository, sessionRepository, accessUtil), pollRepository, meetingRepository,
      sessionRepository, accessUtil, new MeetingActivityLimitUtil(), timeUtil, new StateVersionUtil(),
      roomDataService);

  private final UserEntity host = UserEntity.builder().id(1L).build();
  private final UserEntity guest = UserEntity.builder().id(2L).build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom("room")
      .startedAt(NOW).build();
  private final MeetingPollEntity poll = MeetingPollEntity.builder().id(7L).createdBy(host).question("=1+1?")
      .options(List.of(MeetingPollOptionEntity.builder().id(70L).label("Hai").build(),
          MeetingPollOptionEntity.builder().id(71L).label("Ba").build()))
      .build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(NOW);
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(sessionRepository.findByIdAndMeetingId(44L, 12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(eq(meeting), any(), eq(session))).thenReturn(MeetingJoinModeEnum.DIRECT);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(pollRepository.findByIdAndSessionId(7L, 44L)).thenReturn(Optional.of(poll));
    when(pollRepository.findAllBySessionIdOrderByIdAsc(44L)).thenReturn(List.of(poll));
    when(pollRepository.vote(any(), any(), any(), any())).thenReturn(1);
    List<OptionVotes> votes = List.of(votes(70L, 2));
    when(pollRepository.countVotes(List.of(7L))).thenReturn(votes);
  }

  @Test
  void onlyHostsSeeHiddenResultsUntilThePollCloses() {
    poll.setShowResults(false);
    when(pollRepository.findVotedOptionIds(List.of(7L), 2L)).thenReturn(List.of(70L));

    MeetingPollResponseDto answer = service.vote(CODE, 7L, 70L, guest).getBody().getData();
    assertThat(answer.getMyOptionId()).isEqualTo(70L);
    assertThat(answer.getTotalVotes()).isEqualTo(2);
    assertThat(answer.getOptions()).extracting(Option::count).containsExactly(null, null);
    assertThat(lastBroadcast().getOptions()).extracting(Option::count).containsExactly(null, null);
    assertThat(lastBroadcast().getMyOptionId()).isNull();
    assertThat(service.find(CODE, host).getBody().getData().getFirst().getOptions()).extracting(Option::count)
        .containsExactly(2, 0);

    poll.setStatus(MeetingPollStatusEnum.CLOSED);
    assertThat(service.find(CODE, guest).getBody().getData().getFirst().getOptions()).extracting(Option::count)
        .containsExactly(2, 0);
  }

  @Test
  void refusesWrongVotes() {
    assertThat(service.vote(CODE, 7L, 99L, guest).getStatusCode().value()).isEqualTo(400);
    assertThat(service.vote(CODE, 8L, 70L, guest).getStatusCode().value()).isEqualTo(404);
    when(pollRepository.vote(any(), any(), any(), any())).thenReturn(0);
    assertThat(service.vote(CODE, 7L, 70L, guest).getBody().getErrors()).containsExactly("POLL_CLOSED");
    when(accessUtil.resolveJoinMode(meeting, 2L, session)).thenReturn(MeetingJoinModeEnum.ASK);
    assertThat(service.vote(CODE, 7L, 70L, guest).getBody().getErrors()).containsExactly("NOT_IN_MEETING");
    verifyNoInteractions(roomDataService);
  }

  @Test
  void onlyHostsManagePolls() {
    MeetingPollCreateDto createDto = MeetingPollCreateDto.builder().question("Hỏi?").options(List.of("A", " A "))
        .showResults(true).build();
    assertThat(service.create(CODE, createDto, host).getStatusCode().value()).isEqualTo(400);
    createDto.setOptions(List.of("A", "B"));
    assertThat(service.create(CODE, createDto, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.close(CODE, 7L, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.delete(CODE, 7L, guest).getBody().getErrors()).containsExactly("NOT_HOST");
    verify(pollRepository, never()).save(any());
  }

  @Test
  void hostsExportTheResults() {
    assertThat(service.export(CODE, 44L, guest).getStatusCode().value()).isEqualTo(403);
    String csv = new String((byte[]) service.export(CODE, 44L, host).getBody(), StandardCharsets.UTF_8);
    assertThat(csv).contains("1,\"'=1+1?\",\"Hai\",2,100\r\n", "1,\"'=1+1?\",\"Ba\",0,0\r\n");
  }

  private MeetingPollResponseDto lastBroadcast() {
    ArgumentCaptor<Object> data = ArgumentCaptor.forClass(Object.class);
    verify(roomDataService).broadcast(eq("room"), eq("poll"), eq("POLL_UPDATED"), data.capture());
    return (MeetingPollResponseDto) data.getValue();
  }

  private static OptionVotes votes(Long optionId, int count) {
    OptionVotes votes = mock(OptionVotes.class);
    when(votes.getOptionId()).thenReturn(optionId);
    when(votes.getVoteCount()).thenReturn(count);
    return votes;
  }
}
