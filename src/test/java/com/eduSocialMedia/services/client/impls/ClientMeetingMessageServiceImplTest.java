package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.Limit;

import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingMessageRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingMessageEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomDataService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingChatLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class ClientMeetingMessageServiceImplTest {
  private static final String CODE = "abc-defg-hij";
  private static final String ROOM = "room";

  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final MeetingMessageRepository messageRepository = mock(MeetingMessageRepository.class);
  private final MeetingAccessUtil accessUtil = mock(MeetingAccessUtil.class);
  private final MeetingRoomDataService dataService = mock(MeetingRoomDataService.class);
  private final ClientMeetingMessageServiceImpl service = new ClientMeetingMessageServiceImpl(meetingRepository,
      sessionRepository, messageRepository, accessUtil, new MeetingChatLimitUtil(),
      new MeetingTimeUtil("Asia/Ho_Chi_Minh"), dataService);

  private final UserEntity host = UserEntity.builder().id(1L).build();
  private final UserEntity author = UserEntity.builder().id(2L).fullName("Đức").build();
  private final UserEntity other = UserEntity.builder().id(3L).build();
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code(CODE).build();
  private final MeetingSessionEntity session = MeetingSessionEntity.builder().id(44L).livekitRoom(ROOM).build();

  @BeforeEach
  void setUp() {
    when(meetingRepository.findByCodeAndIsDeletedFalse(CODE)).thenReturn(Optional.of(meeting));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(session));
    when(accessUtil.resolveJoinMode(eq(meeting), any(), eq(session))).thenReturn(MeetingJoinModeEnum.DIRECT);
    when(accessUtil.hasHostRights(meeting, 1L)).thenReturn(true);
    when(messageRepository.save(any())).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void savesTheTrimmedTextThenTellsTheRoom() {
    var response = service.create(CODE, "  <b>chào</b>\0 ", author);

    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getBody().getData().getContent()).isEqualTo("<b>chào</b>");
    verify(dataService).broadcast(ROOM, "chat", "MESSAGE_CREATED", response.getBody().getData());
  }

  @ParameterizedTest
  @CsvSource({ "0, 400", "1, 201", "2000, 201", "2001, 400" })
  void checksTheLengthAfterTrimming(int length, int status) {
    assertThat(service.create(CODE, " " + "a".repeat(length) + " ", author).getStatusCode().value())
        .isEqualTo(status);
  }

  @Test
  void onlyHostsWriteWhenTheChatIsOff() {
    meeting.setAllowChat(false);

    assertThat(service.create(CODE, "a", author).getBody().getErrors()).containsExactly("CHAT_DISABLED");
    assertThat(service.create(CODE, "a", host).getStatusCode().value()).isEqualTo(201);
  }

  @Test
  void outsidersNeitherReadNorWrite() {
    when(accessUtil.resolveJoinMode(meeting, 3L, session)).thenReturn(MeetingJoinModeEnum.ASK);

    assertThat(service.find(CODE, 200, other).getBody().getErrors()).containsExactly("NOT_IN_MEETING");
    assertThat(service.create(CODE, "a", other).getBody().getErrors()).containsExactly("NOT_IN_MEETING");
    verifyNoInteractions(messageRepository, dataService);
  }

  @Test
  void withoutASessionThereIsNothingToReadOrWriteTo() {
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.empty());

    assertThat(service.find(CODE, 200, author).getBody().getData()).isEmpty();
    assertThat(service.create(CODE, "a", author).getBody().getErrors()).containsExactly("MEETING_NOT_LIVE");
  }

  @ParameterizedTest
  @CsvSource({ "-1, 1", "200, 200", "9999, 500" })
  void listsTheLatestMessagesOldestFirst(int limit, int used) {
    when(messageRepository.findAllBySessionIdAndIsDeletedFalseOrderByCreatedAtDescIdDesc(44L, Limit.of(used)))
        .thenReturn(List.of(message(2L), message(1L)));

    assertThat(service.find(CODE, limit, author).getBody().getData()).extracting("id").containsExactly(1L, 2L);
  }

  @Test
  void theAuthorAndHostsDelete() {
    for (UserEntity user : List.of(author, host)) {
      MeetingMessageEntity message = givenMessage();
      assertThat(service.delete(CODE, 5L, user).getStatusCode().value()).isEqualTo(200);
      assertThat(message.getIsDeleted()).isTrue();
    }
    verify(dataService, times(2)).broadcast(ROOM, "chat", "MESSAGE_DELETED", Map.of("id", 5L));

    MeetingMessageEntity message = givenMessage();
    assertThat(service.delete(CODE, 5L, other).getBody().getErrors()).containsExactly("NOT_HOST");
    assertThat(message.getIsDeleted()).isFalse();
  }

  @Test
  void deletingAfterTheCallTellsNobody() {
    session.setEndedAt(LocalDateTime.of(2026, 12, 20, 20, 0));
    givenMessage();

    assertThat(service.delete(CODE, 5L, author).getStatusCode().value()).isEqualTo(200);
    verify(dataService, never()).broadcast(any(), any(), any(), any());
  }

  private MeetingMessageEntity givenMessage() {
    MeetingMessageEntity message = message(5L);
    when(messageRepository.findByIdAndMeetingIdAndIsDeletedFalse(5L, 12L)).thenReturn(Optional.of(message));
    return message;
  }

  private MeetingMessageEntity message(Long id) {
    return MeetingMessageEntity.builder().id(id).session(session).meeting(meeting).user(author).content("a").build();
  }
}
