package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.eduSocialMedia.dtos.meetings.MeetingQuestionResponseDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingQuestionRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingQuestionEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomDataService;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingActivityLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.StateVersionUtil;

class ClientMeetingQuestionServiceImplTest {
  private static final String CODE = "abc-defg-hij";

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingQuestionRepository questionRepository = mock(MeetingQuestionRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingTimeUtil timeUtil = spy(new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final MeetingRoomDataService roomDataService = mock(MeetingRoomDataService.class);
  private final ClientMeetingQuestionServiceImpl service = new ClientMeetingQuestionServiceImpl(
      new LiveMeetingAccessUtil(meetingRepository, sessionRepository, accessUtil), questionRepository,
      new MeetingActivityLimitUtil(), timeUtil, new StateVersionUtil(), roomDataService);

  private final UserEntity host = UserEntity.builder().id(1L).build();
  private final UserEntity author = UserEntity.builder().id(2L).fullName("Đức").build();
  private final UserEntity other = UserEntity.builder().id(3L).build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom("room").build();
  private final MeetingQuestionEntity question = MeetingQuestionEntity.builder().id(7L).user(author).content("Hỏi?")
      .build();

  @BeforeEach
  void setUp() {
    when(timeUtil.now()).thenReturn(LocalDateTime.of(2026, 12, 20, 19, 0));
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(eq(meeting), any(), eq(session))).thenReturn(MeetingJoinModeEnum.DIRECT);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(questionRepository.findByIdAndSessionId(7L, 44L)).thenReturn(Optional.of(question));
    when(questionRepository.findAllBySessionIdOrderByIdAsc(44L)).thenReturn(List.of(question));
  }

  @Test
  void hiddenQuestionsStayWithTheHosts() {
    question.setIsHidden(true);
    assertThat(service.setHidden(CODE, 7L, true, other).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(service.setHidden(CODE, 7L, true, host).getBody().getData().getContent()).isEqualTo("Hỏi?");

    ArgumentCaptor<Object> sent = ArgumentCaptor.forClass(Object.class);
    verify(roomDataService).broadcast(eq("room"), eq("qa"), eq("QUESTION_UPDATED"), sent.capture());
    MeetingQuestionResponseDto data = (MeetingQuestionResponseDto) sent.getValue();
    assertThat(data.getHidden()).isTrue();
    assertThat(data.getContent()).isNull();
    assertThat(data.getFullName()).isNull();

    assertThat(service.find(CODE, host).getBody().getData()).hasSize(1);
    assertThat(service.find(CODE, author).getBody().getData()).isEmpty();
    assertThat(service.toggleUpvote(CODE, 7L, other).getStatusCode().value()).isEqualTo(404);
  }

  @Test
  void upvotesOnceAndTakesItBack() {
    service.toggleUpvote(CODE, 7L, other);
    verify(questionRepository).addUpvote(eq(7L), eq(3L), any());

    when(questionRepository.removeUpvote(7L, 1L)).thenReturn(1);
    service.toggleUpvote(CODE, 7L, host);
    verify(questionRepository, never()).addUpvote(eq(7L), eq(1L), any());
  }

  @Test
  void onlyTheAuthorAndHostsDeleteAQuestion() {
    assertThat(service.delete(CODE, 7L, other).getBody().getErrors()).containsExactly("NOT_HOST");
    verify(questionRepository, never()).deleteQuestion(anyLong());
    assertThat(service.delete(CODE, 7L, author).getStatusCode().value()).isEqualTo(200);
    assertThat(service.delete(CODE, 7L, host).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  void refusesEmptyAndTooLongQuestions() {
    assertThat(service.create(CODE, " \0 ", author).getStatusCode().value()).isEqualTo(400);
    assertThat(service.create(CODE, "a".repeat(1_001), author).getStatusCode().value()).isEqualTo(400);
  }
}
