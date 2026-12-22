package com.eduSocialMedia.services.client.impls;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingLiveParticipantDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingUpdateDto;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingNotificationService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.client.ClientMeetingService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingCodeUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ClientMeetingServiceImpl implements ClientMeetingService {
  private static final int MAX_TITLE_LENGTH = 255;
  // Tolerates clock differences and the time spent filling in the form
  private static final int PAST_START_TOLERANCE_MINUTES = 5;
  private static final int MAX_LIVE_PARTICIPANTS = 6;

  private final MeetingConverter meetingConverter;
  private final MeetingRepository meetingRepository;
  private final MeetingParticipantRepository meetingParticipantRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAdmissionRepository meetingAdmissionRepository;
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final GroupRepository groupRepository;
  private final UserRepository userRepository;
  private final GroupMembershipUtil groupMembershipUtil;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingCodeUtil meetingCodeUtil;
  private final LiveKitService liveKitService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final MeetingRoomControlService meetingRoomControlService;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final MeetingNotificationService meetingNotificationService;
  private final MeetingTimeUtil meetingTimeUtil;
  private final TransactionTemplate transaction;

  /**
   * What is wrong with the request, or null, and whether the invited people must be told.
   */
  private record UpdateResult(String error, boolean invitationChanged) {
  }

  ClientMeetingServiceImpl(MeetingConverter meetingConverter, MeetingRepository meetingRepository,
      MeetingParticipantRepository meetingParticipantRepository, MeetingSessionRepository meetingSessionRepository,
      MeetingAdmissionRepository meetingAdmissionRepository,
      MeetingRecordingRepository meetingRecordingRepository, GroupRepository groupRepository,
      UserRepository userRepository, GroupMembershipUtil groupMembershipUtil, MeetingAccessUtil meetingAccessUtil,
      MeetingCodeUtil meetingCodeUtil, LiveKitService liveKitService,
      MeetingRoomStateService meetingRoomStateService, MeetingRoomControlService meetingRoomControlService,
      MeetingSessionLifecycleService meetingSessionLifecycleService,
      MeetingNotificationService meetingNotificationService, MeetingTimeUtil meetingTimeUtil,
      PlatformTransactionManager transactionManager) {
    this.meetingConverter = meetingConverter;
    this.meetingRepository = meetingRepository;
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAdmissionRepository = meetingAdmissionRepository;
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.groupRepository = groupRepository;
    this.userRepository = userRepository;
    this.groupMembershipUtil = groupMembershipUtil;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingCodeUtil = meetingCodeUtil;
    this.liveKitService = liveKitService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.meetingRoomControlService = meetingRoomControlService;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.meetingNotificationService = meetingNotificationService;
    this.meetingTimeUtil = meetingTimeUtil;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<MeetingResponseDto>> create(MeetingCreateDto createDto, UserEntity me) {
    String scheduleError = findScheduleError(createDto.getScheduledStartAt(), createDto.getScheduledEndAt(), null);
    if (scheduleError != null) {
      return ResponseDto.badRequest(List.of(scheduleError));
    }

    GroupEntity group = null;
    if (createDto.getGroupId() != null) {
      group = this.groupRepository.findByIdAndIsDeletedFalse(createDto.getGroupId()).orElse(null);
      if (group == null) {
        return ResponseDto.notFound("Group not found");
      }
      if (!this.groupMembershipUtil.isManager(group.getId(), me.getId())) {
        return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_GROUP_MANAGER));
      }
    }

    MeetingEntity meeting = this.meetingConverter.toMeetingEntity(createDto);
    meeting.setCode(this.meetingCodeUtil.generateUniqueCode());
    meeting.setHost(me);
    meeting.setGroup(group);
    if (createDto.getTitle() == null || createDto.getTitle().isBlank()) {
      meeting.setTitle(defaultTitle(group, me));
    }
    if (createDto.getHostMustJoinFirst() == null) {
      meeting.setHostMustJoinFirst(group != null);
    }
    meeting = this.meetingRepository.save(meeting);

    saveParticipant(meeting, me, MeetingParticipantRoleEnum.HOST);
    List<UserEntity> invitees = findInvitees(createDto.getInviteeIds(), me);
    for (UserEntity invitee : invitees) {
      saveParticipant(meeting, invitee, MeetingParticipantRoleEnum.INVITEE);
    }
    if (meeting.getScheduledStartAt() != null) {
      this.meetingNotificationService.sendInvitations(meeting, invitees, List.of(), me);
    }

    return ResponseDto.created(this.meetingConverter.toMeetingResponseDto(meeting, null));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<MeetingResponseDto>>> find(MeetingFindDto query,
      Pageable pageable, UserEntity me) {
    Page<MeetingEntity> pageResult = this.meetingRepository.findAll(
        this.meetingRepository.hasCriteria(query, me.getId(), this.groupMembershipUtil.findGroupIds(me.getId()),
            this.meetingTimeUtil.now()),
        PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));

    List<Long> meetingIds = pageResult.getContent().stream().map(MeetingEntity::getId).toList();
    Map<Long, MeetingSessionEntity> activeSessions = this.meetingSessionRepository
        .findAllByMeetingIdInAndEndedAtIsNull(meetingIds).stream()
        .collect(Collectors.toMap(session -> session.getMeeting().getId(), Function.identity()));

    List<MeetingResponseDto> responseDtos = pageResult.getContent().stream()
        .map(meeting -> this.meetingConverter.toMeetingResponseDto(meeting, activeSessions.get(meeting.getId())))
        .toList();

    return ResponseDto.success(ResponseSpecification.<MeetingResponseDto>builder()
        .page(pageResult.getNumber())
        .size(pageResult.getSize())
        .totalPages(pageResult.getTotalPages())
        .items(responseDtos)
        .build());
  }

  // Not transactional: it calls LiveKit, which must not hold a database connection
  @Override
  public ResponseEntity<ResponseDto<MeetingDetailResponseDto>> findByCode(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return meetingNotFound();
    }

    MeetingSessionEntity session = findActiveSession(meeting);
    MeetingDetailResponseDto responseDto = this.meetingConverter.toMeetingDetailResponseDto(meeting, session);
    responseDto.setMyRole(this.meetingAccessUtil.resolveRole(meeting, me.getId()));
    responseDto.setJoinMode(this.meetingAccessUtil.resolveJoinMode(meeting, me.getId(), session));
    responseDto.setRecordingActive(session != null
        && this.meetingRecordingRepository.findRunning(session.getId()).isPresent());
    if (session != null) {
      responseDto.setMyAdmissionStatus(this.meetingAdmissionRepository
          .findBySessionIdAndUserId(session.getId(), me.getId())
          .map(MeetingAdmissionEntity::getStatus).orElse(null));
    }
    fillLiveParticipants(responseDto, session, me);

    return ResponseDto.success(responseDto);
  }

  // Not transactional: a running room is updated through LiveKit
  @Override
  public ResponseEntity<ResponseDto<MeetingResponseDto>> update(String code, MeetingUpdateDto updateDto,
      UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return meetingNotFound();
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }

    if (updateDto.getTitle() != null && updateDto.getTitle().isBlank()) {
      return ResponseDto.badRequest(List.of("Title is not blank"));
    }
    Long meetingId = meeting.getId();
    UpdateResult result = this.transaction.execute(status -> applyUpdate(meetingId, updateDto));
    if (result.error() != null) {
      return ResponseDto.badRequest(List.of(result.error()));
    }
    // Read again for the new updatedAt, with the host and the group
    meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return meetingNotFound();
    }

    if (result.invitationChanged()) {
      this.meetingNotificationService.sendUpdate(meeting);
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session != null) {
      this.meetingRoomStateService.pushRoomMetadata(meeting);
      // Whenever given, not only when changed: sending the same request again repairs a failed update
      if (updateDto.getAllowMicrophone() != null || updateDto.getAllowCamera() != null
          || updateDto.getAllowScreenShare() != null) {
        this.meetingRoomControlService.applyPublishSettings(meeting, session.getLivekitRoom());
      }
    }
    return ResponseDto.success(this.meetingConverter.toMeetingResponseDto(meeting, session));
  }

  /**
   * Saving writes every column, so the row is read again under a lock: otherwise a second change made at the same
   * time would bring back the old value of the first one.
   */
  private UpdateResult applyUpdate(Long meetingId, MeetingUpdateDto updateDto) {
    MeetingEntity meeting = this.meetingRepository.lockById(meetingId).orElse(null);
    if (meeting == null) {
      return new UpdateResult(null, false);
    }
    String scheduleError = findScheduleError(updateDto.getScheduledStartAt(), updateDto.getScheduledEndAt(),
        meeting.getScheduledStartAt());
    if (scheduleError != null) {
      return new UpdateResult(scheduleError, false);
    }

    String oldTitle = meeting.getTitle();
    LocalDateTime oldStart = meeting.getScheduledStartAt();
    LocalDateTime oldEnd = meeting.getScheduledEndAt();
    this.meetingConverter.copyToMeetingEntity(updateDto, meeting);
    boolean startChanged = !Objects.equals(oldStart, meeting.getScheduledStartAt());
    boolean invitationChanged = startChanged || !Objects.equals(oldEnd, meeting.getScheduledEndAt())
        || !oldTitle.equals(meeting.getTitle());
    if (startChanged) {
      meeting.setReminderSentAt(null);
    }
    if (invitationChanged) {
      meeting.setIcsSequence(meeting.getIcsSequence() + 1);
    }
    this.meetingRepository.save(meeting);
    return new UpdateResult(null, invitationChanged);
  }

  // Not transactional: ending the call goes through LiveKit
  @Override
  public ResponseEntity<ResponseDto<Object>> delete(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return meetingNotFound();
    }
    if (this.meetingAccessUtil.resolveRole(meeting, me.getId()) != MeetingRoleEnum.HOST) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }

    this.meetingSessionLifecycleService.endActiveSession(meeting);
    meeting.setIsDeleted(true);
    meeting.setIcsSequence(meeting.getIcsSequence() + 1);
    this.meetingRepository.save(meeting);
    this.meetingNotificationService.sendCancellation(meeting);

    return ResponseDto.success(null);
  }

  private <T> ResponseEntity<ResponseDto<T>> meetingNotFound() {
    return ResponseDto.notFound("Meeting not found");
  }

  private MeetingSessionEntity findActiveSession(MeetingEntity meeting) {
    return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
  }

  /**
   * What is wrong with the schedule, or null. A start equal to currentStart may be in the past, so a meeting
   * that has already begun can still be edited.
   */
  private String findScheduleError(LocalDateTime start, LocalDateTime end, LocalDateTime currentStart) {
    if (start == null && end == null) {
      return null;
    }
    if (start == null || end == null) {
      return "Scheduled start and end must be set together";
    }
    if (!end.isAfter(start)) {
      return "Scheduled end must be after the start";
    }
    LocalDateTime earliest = this.meetingTimeUtil.now().minusMinutes(PAST_START_TOLERANCE_MINUTES);
    if (start.isBefore(earliest) && !start.equals(currentStart)) {
      return "Scheduled start must not be in the past";
    }
    return null;
  }

  private String defaultTitle(GroupEntity group, UserEntity host) {
    String title = group != null ? "Họp nhóm " + group.getName() : "Cuộc họp của " + host.getFullName();
    return title.length() <= MAX_TITLE_LENGTH ? title : title.substring(0, MAX_TITLE_LENGTH);
  }

  private List<UserEntity> findInvitees(List<Long> inviteeIds, UserEntity host) {
    if (inviteeIds == null) {
      return List.of();
    }
    List<Long> ids = inviteeIds.stream()
        .filter(Objects::nonNull)
        .filter(id -> !id.equals(host.getId()))
        .distinct()
        .toList();
    return this.userRepository.findAllById(ids).stream()
        .filter(user -> Boolean.TRUE.equals(user.getIsActive()) && !Boolean.TRUE.equals(user.getIsDeleted()))
        .toList();
  }

  private void saveParticipant(MeetingEntity meeting, UserEntity user, MeetingParticipantRoleEnum role) {
    this.meetingParticipantRepository.save(MeetingParticipantEntity.builder()
        .meeting(meeting)
        .user(user)
        .role(role)
        .build());
  }

  private void fillLiveParticipants(MeetingDetailResponseDto responseDto, MeetingSessionEntity session,
      UserEntity me) {
    List<ParticipantInfo> people = List.of();
    if (session != null) {
      try {
        people = this.liveKitService.listParticipants(session.getLivekitRoom()).stream()
            .filter(participant -> LiveKitIdentityUtil.isPerson(participant.getIdentity()))
            .toList();
      } catch (LiveKitException ex) {
        // The waiting screen still works without the list of people in the call
        log.warn("Could not list the participants of room {}: {}", session.getLivekitRoom(), ex.getMessage());
      }
    }

    String myIdentity = LiveKitIdentityUtil.identityOf(me.getId());
    responseDto.setAlreadyInCall(people.stream().anyMatch(person -> person.getIdentity().equals(myIdentity)));
    responseDto.setLiveParticipantCount(people.size());
    responseDto.setLiveParticipants(people.stream()
        .limit(MAX_LIVE_PARTICIPANTS)
        .map(this::toLiveParticipantDto)
        .toList());
  }

  private MeetingLiveParticipantDto toLiveParticipantDto(ParticipantInfo participant) {
    Map<String, Object> metadata = this.meetingRoomStateService.parseParticipantMetadata(participant.getMetadata());
    return MeetingLiveParticipantDto.builder()
        // Null for guests
        .userId(LiveKitIdentityUtil.userIdOf(participant.getIdentity()))
        .fullName((String) metadata.getOrDefault("fullName", participant.getName()))
        .avatar((String) metadata.get("avatar"))
        .build();
  }
}
