package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingQuestionResponseDto;
import com.eduSocialMedia.repositories.MeetingQuestionRepository;
import com.eduSocialMedia.repositories.MeetingQuestionRepository.QuestionUpvotes;
import com.eduSocialMedia.repositories.entities.MeetingQuestionEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomDataService;
import com.eduSocialMedia.services.client.ClientMeetingQuestionService;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil.Access;
import com.eduSocialMedia.utils.MeetingActivityLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.StateVersionUtil;

/**
 * Not transactional: the repositories commit each change before LiveKit tells the room about it.
 */
@Service
public class ClientMeetingQuestionServiceImpl implements ClientMeetingQuestionService {
  private static final String TOPIC = "qa";
  private static final int MAX_CONTENT_LENGTH = 1_000;

  private final LiveMeetingAccessUtil liveMeetingAccessUtil;
  private final MeetingQuestionRepository meetingQuestionRepository;
  private final MeetingActivityLimitUtil meetingActivityLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final StateVersionUtil stateVersionUtil;
  private final MeetingRoomDataService meetingRoomDataService;

  ClientMeetingQuestionServiceImpl(LiveMeetingAccessUtil liveMeetingAccessUtil,
      MeetingQuestionRepository meetingQuestionRepository, MeetingActivityLimitUtil meetingActivityLimitUtil,
      MeetingTimeUtil meetingTimeUtil, StateVersionUtil stateVersionUtil,
      MeetingRoomDataService meetingRoomDataService) {
    this.liveMeetingAccessUtil = liveMeetingAccessUtil;
    this.meetingQuestionRepository = meetingQuestionRepository;
    this.meetingActivityLimitUtil = meetingActivityLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.stateVersionUtil = stateVersionUtil;
    this.meetingRoomDataService = meetingRoomDataService;
  }

  @Override
  public ResponseEntity<ResponseDto<List<MeetingQuestionResponseDto>>> find(String code, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      long version = this.stateVersionUtil.next();
      List<MeetingQuestionEntity> questions = this.meetingQuestionRepository
          .findAllBySessionIdOrderByIdAsc(access.session().getId()).stream()
          .filter(question -> canSee(question, access))
          .toList();
      if (questions.isEmpty()) {
        return ResponseDto.success(List.of());
      }
      List<Long> ids = questions.stream().map(MeetingQuestionEntity::getId).toList();
      Map<Long, Integer> upvotes = countUpvotes(ids);
      Set<Long> mine = this.meetingQuestionRepository.findUpvotedIds(ids, me.getId());
      return ResponseDto.success(questions.stream()
          .map(question -> toDto(question, upvotes, mine.contains(question.getId()), version))
          .toList());
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> create(String code, String content, UserEntity me) {
    // PostgreSQL refuses the null character in text
    String text = content.replace("\0", "").strip();
    if (text.isEmpty()) {
      return ResponseDto.badRequest(List.of("Content is required"));
    }
    if (text.length() > MAX_CONTENT_LENGTH) {
      return ResponseDto.badRequest(List.of("Content maximum length is 1000 characters"));
    }

    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      if (!this.meetingActivityLimitUtil.tryAcquire(me.getId(), this.meetingTimeUtil.now())) {
        return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
      }
      MeetingQuestionEntity question = this.meetingQuestionRepository.save(MeetingQuestionEntity.builder()
          .session(access.session())
          .user(me)
          .content(text)
          .build());
      return ResponseDto.created(broadcast(access, question.getId(), me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> toggleUpvote(String code, Long id, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      MeetingQuestionEntity question = find(id, access);
      if (question == null) {
        return ResponseDto.notFound("Question not found");
      }
      if (!this.meetingActivityLimitUtil.tryAcquire(me.getId(), this.meetingTimeUtil.now())) {
        return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
      }
      if (this.meetingQuestionRepository.removeUpvote(id, me.getId()) == 0) {
        this.meetingQuestionRepository.addUpvote(id, me.getId(), this.meetingTimeUtil.now());
      }
      return answer(broadcast(access, id, me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> setAnswered(String code, Long id, boolean answered,
      UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      if (find(id, access) == null) {
        return ResponseDto.notFound("Question not found");
      }
      this.meetingQuestionRepository.setAnswered(id, answered);
      return answer(broadcast(access, id, me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> setHidden(String code, Long id, boolean hidden,
      UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      if (find(id, access) == null) {
        return ResponseDto.notFound("Question not found");
      }
      this.meetingQuestionRepository.setHidden(id, hidden);
      return answer(broadcast(access, id, me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> delete(String code, Long id, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      MeetingQuestionEntity question = this.meetingQuestionRepository
          .findByIdAndSessionId(id, access.session().getId()).orElse(null);
      boolean isMine = question != null && question.getUser().getId().equals(me.getId());
      // A hidden question can still be deleted by its author
      if (question == null || (!isMine && !canSee(question, access))) {
        return ResponseDto.notFound("Question not found");
      }
      if (!isMine && !access.isHost()) {
        return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
      }
      this.meetingQuestionRepository.deleteQuestion(id);
      this.meetingRoomDataService.broadcast(access.session().getLivekitRoom(), TOPIC, "QUESTION_DELETED",
          Map.of("id", id));
      return ResponseDto.success(null);
    });
  }

  private MeetingQuestionEntity find(Long id, Access access) {
    return this.meetingQuestionRepository.findByIdAndSessionId(id, access.session().getId())
        .filter(question -> canSee(question, access))
        .orElse(null);
  }

  private static boolean canSee(MeetingQuestionEntity question, Access access) {
    return access.isHost() || !Boolean.TRUE.equals(question.getIsHidden());
  }

  /**
   * Tells the room about the question as it is now: only that it is hidden, when it is. Returns it as the user sees
   * it, or null when it has just been deleted.
   */
  private MeetingQuestionResponseDto broadcast(Access access, Long id, UserEntity me) {
    MeetingSessionEntity session = access.session();
    long version = this.stateVersionUtil.next();
    MeetingQuestionEntity question = this.meetingQuestionRepository.findByIdAndSessionId(id, session.getId())
        .orElse(null);
    if (question == null) {
      return null;
    }
    Map<Long, Integer> upvotes = countUpvotes(List.of(id));
    this.meetingRoomDataService.broadcast(session.getLivekitRoom(), TOPIC, "QUESTION_UPDATED",
        Boolean.TRUE.equals(question.getIsHidden())
            ? MeetingQuestionResponseDto.builder().id(id).hidden(true).version(version).build()
            : toDto(question, upvotes, null, version));
    return toDto(question, upvotes,
        this.meetingQuestionRepository.findUpvotedIds(List.of(id), me.getId()).contains(id), version);
  }

  private static ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> answer(
      MeetingQuestionResponseDto questionOrNull) {
    return questionOrNull == null ? ResponseDto.notFound("Question not found") : ResponseDto.success(questionOrNull);
  }

  private Map<Long, Integer> countUpvotes(List<Long> ids) {
    return this.meetingQuestionRepository.countUpvotes(ids).stream()
        .collect(Collectors.toMap(QuestionUpvotes::getQuestionId, QuestionUpvotes::getUpvoteCount));
  }

  private static MeetingQuestionResponseDto toDto(MeetingQuestionEntity question, Map<Long, Integer> upvotes,
      Boolean upvotedByMe, long version) {
    UserEntity user = question.getUser();
    return MeetingQuestionResponseDto.builder()
        .id(question.getId())
        .userId(user.getId())
        .fullName(user.getFullName())
        .avatar(user.getAvatar())
        .content(question.getContent())
        .answered(question.getIsAnswered())
        .hidden(question.getIsHidden())
        .upvoteCount(upvotes.getOrDefault(question.getId(), 0))
        .upvotedByMe(upvotedByMe)
        .createdAt(question.getCreatedAt())
        .version(version)
        .build();
  }
}
