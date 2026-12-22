package com.eduSocialMedia.services.client.impls;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollResponseDto;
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
import com.eduSocialMedia.services.client.ClientMeetingPollService;
import com.eduSocialMedia.utils.CsvUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil.Access;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingActivityLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.StateVersionUtil;

/**
 * Not transactional: the repositories commit each change before LiveKit tells the room about it.
 */
@Service
public class ClientMeetingPollServiceImpl implements ClientMeetingPollService {
  private static final String TOPIC = "poll";
  private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

  private final LiveMeetingAccessUtil liveMeetingAccessUtil;
  private final MeetingPollRepository meetingPollRepository;
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingActivityLimitUtil meetingActivityLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final StateVersionUtil stateVersionUtil;
  private final MeetingRoomDataService meetingRoomDataService;

  ClientMeetingPollServiceImpl(LiveMeetingAccessUtil liveMeetingAccessUtil,
      MeetingPollRepository meetingPollRepository, MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingAccessUtil meetingAccessUtil,
      MeetingActivityLimitUtil meetingActivityLimitUtil, MeetingTimeUtil meetingTimeUtil,
      StateVersionUtil stateVersionUtil, MeetingRoomDataService meetingRoomDataService) {
    this.liveMeetingAccessUtil = liveMeetingAccessUtil;
    this.meetingPollRepository = meetingPollRepository;
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingActivityLimitUtil = meetingActivityLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.stateVersionUtil = stateVersionUtil;
    this.meetingRoomDataService = meetingRoomDataService;
  }

  @Override
  public ResponseEntity<ResponseDto<List<MeetingPollResponseDto>>> find(String code, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      long version = this.stateVersionUtil.next();
      List<MeetingPollEntity> polls = this.meetingPollRepository
          .findAllBySessionIdOrderByIdAsc(access.session().getId());
      if (polls.isEmpty()) {
        return ResponseDto.success(List.of());
      }
      List<Long> pollIds = polls.stream().map(MeetingPollEntity::getId).toList();
      Map<Long, Integer> votes = countVotes(pollIds);
      Set<Long> mine = new HashSet<>(this.meetingPollRepository.findVotedOptionIds(pollIds, me.getId()));
      return ResponseDto.success(
          polls.stream().map(poll -> toDto(poll, votes, mine, access.isHost(), version)).toList());
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingPollResponseDto>> create(String code, MeetingPollCreateDto createDto,
      UserEntity me) {
    List<String> labels = createDto.getOptions().stream().map(ClientMeetingPollServiceImpl::clean).toList();
    String question = clean(createDto.getQuestion());
    if (question.isEmpty() || labels.contains("")) {
      return ResponseDto.badRequest(List.of("Question and options cannot be empty"));
    }
    if (new HashSet<>(labels).size() < labels.size()) {
      return ResponseDto.badRequest(List.of("Options must be different"));
    }

    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      MeetingPollEntity poll = MeetingPollEntity.builder()
          .session(access.session())
          .createdBy(me)
          .question(question)
          .showResults(createDto.getShowResults())
          .build();
      IntStream.range(0, labels.size()).forEach(index -> poll.getOptions().add(MeetingPollOptionEntity.builder()
          .poll(poll)
          .label(labels.get(index))
          .sortOrder(index)
          .build()));
      this.meetingPollRepository.save(poll);
      return ResponseDto.created(broadcast(access, poll.getId(), me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingPollResponseDto>> vote(String code, Long id, Long optionId,
      UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      MeetingPollEntity poll = this.meetingPollRepository.findByIdAndSessionId(id, access.session().getId())
          .orElse(null);
      if (poll == null) {
        return ResponseDto.notFound("Poll not found");
      }
      if (poll.getOptions().stream().noneMatch(option -> option.getId().equals(optionId))) {
        return ResponseDto.badRequest(List.of("Option not found"));
      }
      if (!this.meetingActivityLimitUtil.tryAcquire(me.getId(), this.meetingTimeUtil.now())) {
        return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
      }
      if (this.meetingPollRepository.vote(id, optionId, me.getId(), this.meetingTimeUtil.now()) == 0) {
        return ResponseDto.conflict(List.of(MeetingErrorCode.POLL_CLOSED));
      }
      return answer(broadcast(access, id, me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingPollResponseDto>> close(String code, Long id, UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      if (this.meetingPollRepository.findByIdAndSessionId(id, access.session().getId()).isEmpty()) {
        return ResponseDto.notFound("Poll not found");
      }
      this.meetingPollRepository.close(id);
      return answer(broadcast(access, id, me));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> delete(String code, Long id, UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      if (this.meetingPollRepository.findByIdAndSessionId(id, access.session().getId()).isEmpty()) {
        return ResponseDto.notFound("Poll not found");
      }
      this.meetingPollRepository.deletePoll(id);
      this.meetingRoomDataService.broadcast(access.session().getLivekitRoom(), TOPIC, "POLL_DELETED",
          Map.of("id", id));
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<?> export(String code, Long sessionId, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = this.meetingSessionRepository.findByIdAndMeetingId(sessionId, meeting.getId())
        .orElse(null);
    if (session == null) {
      return ResponseDto.notFound("Session not found");
    }

    String fileName = "binh-chon-" + code + "-" + FILE_TIME.format(session.getStartedAt()) + ".csv";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(fileName).build().toString())
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(toCsv(this.meetingPollRepository.findAllBySessionIdOrderByIdAsc(sessionId)));
  }

  private byte[] toCsv(List<MeetingPollEntity> polls) {
    Map<Long, Integer> votes = polls.isEmpty() ? Map.of()
        : countVotes(polls.stream().map(MeetingPollEntity::getId).toList());
    List<List<?>> rows = new ArrayList<>();
    rows.add(List.of("STT", "Câu hỏi", "Đáp án", "Số phiếu", "Tỉ lệ (%)"));
    for (int index = 0; index < polls.size(); index++) {
      MeetingPollEntity poll = polls.get(index);
      int total = totalOf(poll, votes);
      for (MeetingPollOptionEntity option : poll.getOptions()) {
        int count = votes.getOrDefault(option.getId(), 0);
        rows.add(List.of(index + 1, poll.getQuestion(), option.getLabel(), count,
            total == 0 ? 0 : Math.round(count * 100.0 / total)));
      }
    }
    return CsvUtil.toCsv(rows);
  }

  /**
   * Tells the room about the poll as it is now. Returns it as the user may see it, or null when it has just been
   * deleted.
   */
  private MeetingPollResponseDto broadcast(Access access, Long pollId, UserEntity me) {
    MeetingSessionEntity session = access.session();
    long version = this.stateVersionUtil.next();
    MeetingPollEntity poll = this.meetingPollRepository.findByIdAndSessionId(pollId, session.getId()).orElse(null);
    if (poll == null) {
      return null;
    }
    Map<Long, Integer> votes = countVotes(List.of(pollId));
    this.meetingRoomDataService.broadcast(session.getLivekitRoom(), TOPIC, "POLL_UPDATED",
        toDto(poll, votes, Set.of(), false, version));
    Set<Long> mine = new HashSet<>(this.meetingPollRepository.findVotedOptionIds(List.of(pollId), me.getId()));
    return toDto(poll, votes, mine, access.isHost(), version);
  }

  private static ResponseEntity<ResponseDto<MeetingPollResponseDto>> answer(MeetingPollResponseDto pollOrNull) {
    return pollOrNull == null ? ResponseDto.notFound("Poll not found") : ResponseDto.success(pollOrNull);
  }

  private Map<Long, Integer> countVotes(List<Long> pollIds) {
    return this.meetingPollRepository.countVotes(pollIds).stream()
        .collect(Collectors.toMap(OptionVotes::getOptionId, OptionVotes::getVoteCount));
  }

  private static int totalOf(MeetingPollEntity poll, Map<Long, Integer> votes) {
    return poll.getOptions().stream().mapToInt(option -> votes.getOrDefault(option.getId(), 0)).sum();
  }

  private static MeetingPollResponseDto toDto(MeetingPollEntity poll, Map<Long, Integer> votes, Set<Long> mine,
      boolean isHost, long version) {
    boolean canSeeCounts = isHost || Boolean.TRUE.equals(poll.getShowResults())
        || poll.getStatus() == MeetingPollStatusEnum.CLOSED;
    return MeetingPollResponseDto.builder()
        .id(poll.getId())
        .createdById(poll.getCreatedBy().getId())
        .question(poll.getQuestion())
        .status(poll.getStatus())
        .showResults(poll.getShowResults())
        .options(poll.getOptions().stream()
            .map(option -> new MeetingPollResponseDto.Option(option.getId(), option.getLabel(),
                canSeeCounts ? votes.getOrDefault(option.getId(), 0) : null))
            .toList())
        .totalVotes(totalOf(poll, votes))
        .myOptionId(poll.getOptions().stream().map(MeetingPollOptionEntity::getId).filter(mine::contains).findFirst()
            .orElse(null))
        .createdAt(poll.getCreatedAt())
        .version(version)
        .build();
  }

  // PostgreSQL refuses the null character in text
  private static String clean(String text) {
    return text.replace("\0", "").strip();
  }
}
