package com.eduSocialMedia.services.client.impls;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomResponseDto.Member;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomsCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutAssignmentEntity;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutRoomEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingBreakoutService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.client.ClientMeetingBreakoutService;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingActivityLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

/**
 * Not transactional: LiveKit must not hold a database connection.
 */
@Service
public class ClientMeetingBreakoutServiceImpl implements ClientMeetingBreakoutService {
  private final LiveMeetingAccessUtil liveMeetingAccessUtil;
  private final MeetingBreakoutRoomRepository breakoutRoomRepository;
  private final UserRepository userRepository;
  private final MeetingBreakoutService meetingBreakoutService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final LiveKitService liveKitService;
  private final RealtimeService realtimeService;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingActivityLimitUtil meetingActivityLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final TaskScheduler taskScheduler;

  ClientMeetingBreakoutServiceImpl(LiveMeetingAccessUtil liveMeetingAccessUtil,
      MeetingBreakoutRoomRepository breakoutRoomRepository, UserRepository userRepository,
      MeetingBreakoutService meetingBreakoutService, MeetingRoomStateService meetingRoomStateService,
      LiveKitService liveKitService, RealtimeService realtimeService, MeetingAccessUtil meetingAccessUtil,
      MeetingActivityLimitUtil meetingActivityLimitUtil, MeetingTimeUtil meetingTimeUtil,
      @Qualifier("taskScheduler") TaskScheduler taskScheduler) {
    this.liveMeetingAccessUtil = liveMeetingAccessUtil;
    this.breakoutRoomRepository = breakoutRoomRepository;
    this.userRepository = userRepository;
    this.meetingBreakoutService = meetingBreakoutService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.liveKitService = liveKitService;
    this.realtimeService = realtimeService;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingActivityLimitUtil = meetingActivityLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.taskScheduler = taskScheduler;
  }

  @Override
  public ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> shuffle(String code, int roomCount,
      UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      Set<Long> hostIds = new HashSet<>(this.meetingAccessUtil.findHostUserIds(access.meeting()));
      List<UserEntity> users = new ArrayList<>(this.userRepository.findAllById(
          findPresentUserIds(access.session()).stream().filter(userId -> !hostIds.contains(userId)).toList()));
      Collections.shuffle(users);
      return ResponseDto.success(IntStream.range(0, roomCount)
          .mapToObj(room -> BreakoutRoomResponseDto.builder()
              .name("Phòng " + (room + 1))
              .closing(false)
              .members(IntStream.range(0, users.size()).filter(index -> index % roomCount == room)
                  .mapToObj(index -> toMember(users.get(index))).toList())
              .build())
          .toList());
    });
  }

  @Override
  public ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> open(String code,
      BreakoutRoomsCreateDto createDto, UserEntity me) {
    List<Long> userIds = createDto.getRooms().stream().flatMap(room -> room.getUserIds().stream()).toList();
    if (new HashSet<>(userIds).size() < userIds.size()) {
      return ResponseDto.badRequest(List.of("A user can only be in one room"));
    }

    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      MeetingSessionEntity session = access.session();
      if (this.breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(session.getId())) {
        return ResponseDto.conflict(List.of(MeetingErrorCode.BREAKOUTS_ALREADY_OPEN));
      }

      Set<Long> present = findPresentUserIds(session);
      Map<Long, UserEntity> users = this.userRepository
          .findAllById(userIds.stream().filter(present::contains).toList()).stream()
          .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
      LocalDateTime now = this.meetingTimeUtil.now();
      LocalDateTime endsAt = createDto.getDurationMinutes() == null ? null
          : now.plusMinutes(createDto.getDurationMinutes());
      // Goes on counting from the rooms opened before: names are used once
      int firstIndex = this.breakoutRoomRepository.countBySessionId(session.getId()) + 1;
      List<MeetingBreakoutRoomEntity> rooms = IntStream.range(0, createDto.getRooms().size())
          .mapToObj(index -> toEntity(createDto.getRooms().get(index), users, session,
              session.getLivekitRoom() + "-br" + (firstIndex + index), endsAt))
          .toList();
      try {
        this.breakoutRoomRepository.saveAll(rooms);
      } catch (DataIntegrityViolationException ex) {
        // Another host opened rooms at the same moment, which took the same names
        return ResponseDto.conflict(List.of(MeetingErrorCode.BREAKOUTS_ALREADY_OPEN));
      }

      if (endsAt != null) {
        this.taskScheduler.schedule(this.meetingBreakoutService::closeDue,
            this.meetingTimeUtil.atZone(endsAt).toInstant());
      }
      rooms.forEach(room -> this.realtimeService.sendToUsers(
          room.getAssignments().stream().map(assignment -> assignment.getUser().getId()).toList(),
          RealtimeEventDto.of(RealtimeEventType.BREAKOUT_ASSIGNED, code,
              new MeetingEventData.BreakoutAssigned(room.getId(), room.getName(), endsAt), now)));
      return ResponseDto.created(rooms.stream().map(ClientMeetingBreakoutServiceImpl::toDto).toList());
    });
  }

  @Override
  public ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> find(String code, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me,
        access -> ResponseDto.success(this.breakoutRoomRepository
            .findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(access.session().getId()).stream()
            .map(ClientMeetingBreakoutServiceImpl::toDto)
            .toList()));
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingJoinResponseDto>> join(String code, Long id, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      MeetingBreakoutRoomEntity room = this.breakoutRoomRepository
          .findByIdAndSessionIdAndClosedAtIsNull(id, access.session().getId()).orElse(null);
      if (room == null) {
        return ResponseDto.notFound("Breakout room not found");
      }
      if (!access.isHost() && !room.isAssigned(me.getId())) {
        return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_ASSIGNED));
      }
      if (room.getClosesAt() != null) {
        return ResponseDto.conflict(List.of(MeetingErrorCode.BREAKOUT_CLOSING));
      }

      // Created again when it was empty for too long
      String roomName = room.getLivekitRoom();
      this.liveKitService.ensureRoom(roomName, this.meetingRoomStateService.buildBreakoutMetadata(access.meeting(),
          access.session(), id));
      MeetingRoleEnum role = this.meetingAccessUtil.resolveRole(access.meeting(), me.getId());
      String identity = LiveKitIdentityUtil.identityOf(me.getId());
      String token = this.liveKitService.createJoinToken(roomName, identity, me.getFullName(),
          this.meetingRoomStateService.buildBreakoutParticipantMetadata(me, role, id),
          this.meetingAccessUtil.publishSources(access.meeting(), role));
      return ResponseDto.success(MeetingJoinResponseDto.builder()
          .serverUrl(this.liveKitService.getClientUrl())
          .token(token)
          .identity(identity)
          .roomName(roomName)
          .sessionId(access.session().getId())
          .role(role)
          .build());
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> close(String code, UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      // Closing them twice is fine
      this.meetingBreakoutService.close(access.meeting(), access.session());
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> askForHelp(String code, UserEntity me) {
    return this.liveMeetingAccessUtil.asParticipant(code, me, access -> {
      MeetingBreakoutRoomEntity room = this.breakoutRoomRepository
          .findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(access.session().getId()).stream()
          .filter(open -> open.isAssigned(me.getId()))
          .findFirst()
          .orElse(null);
      if (room == null) {
        return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_ASSIGNED));
      }
      LocalDateTime now = this.meetingTimeUtil.now();
      if (!this.meetingActivityLimitUtil.tryAcquire(me.getId(), now)) {
        return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
      }
      this.realtimeService.sendToUsers(this.meetingAccessUtil.findHostUserIds(access.meeting()),
          RealtimeEventDto.of(RealtimeEventType.BREAKOUT_HELP_REQUESTED, code,
              new MeetingEventData.BreakoutHelpRequested(room.getId(), room.getName(), me.getId(),
                  me.getFullName()),
              now));
      return ResponseDto.success(null);
    });
  }

  /**
   * Users in the main room, without guests.
   */
  private Set<Long> findPresentUserIds(MeetingSessionEntity session) {
    return this.liveKitService.listParticipants(session.getLivekitRoom()).stream()
        .map(participant -> LiveKitIdentityUtil.userIdOf(participant.getIdentity()))
        .filter(userId -> userId != null)
        .collect(Collectors.toSet());
  }

  private static MeetingBreakoutRoomEntity toEntity(BreakoutRoomsCreateDto.Room room, Map<Long, UserEntity> users,
      MeetingSessionEntity session, String livekitRoom, LocalDateTime endsAt) {
    MeetingBreakoutRoomEntity entity = MeetingBreakoutRoomEntity.builder()
        .session(session)
        .name(room.getName().replace("\0", "").strip())
        .livekitRoom(livekitRoom)
        .endsAt(endsAt)
        .build();
    room.getUserIds().stream().filter(users::containsKey).forEach(userId -> entity.getAssignments()
        .add(MeetingBreakoutAssignmentEntity.builder().breakoutRoom(entity).user(users.get(userId)).build()));
    return entity;
  }

  private static BreakoutRoomResponseDto toDto(MeetingBreakoutRoomEntity room) {
    return BreakoutRoomResponseDto.builder()
        .id(room.getId())
        .name(room.getName())
        .endsAt(room.getEndsAt())
        .closing(room.getClosesAt() != null)
        .members(room.getAssignments().stream().map(assignment -> toMember(assignment.getUser())).toList())
        .build();
  }

  private static Member toMember(UserEntity user) {
    return new Member(user.getId(), user.getFullName(), user.getAvatar());
  }
}
