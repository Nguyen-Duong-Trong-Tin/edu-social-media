package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.enums.MeetingTrackSourceEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.client.ClientMeetingHostService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;

/**
 * No method here is transactional: they all call LiveKit, which must not hold a database connection.
 */
@Service
public class ClientMeetingHostServiceImpl implements ClientMeetingHostService {
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingParticipantRepository meetingParticipantRepository;
  private final MeetingAdmissionRepository meetingAdmissionRepository;
  private final UserRepository userRepository;
  private final GroupMembershipUtil groupMembershipUtil;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final LiveKitService liveKitService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final MeetingRoomControlService meetingRoomControlService;
  private final TransactionTemplate transaction;

  ClientMeetingHostServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingParticipantRepository meetingParticipantRepository,
      MeetingAdmissionRepository meetingAdmissionRepository, UserRepository userRepository,
      GroupMembershipUtil groupMembershipUtil, MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil,
      LiveKitService liveKitService, MeetingRoomStateService meetingRoomStateService,
      MeetingRoomControlService meetingRoomControlService, PlatformTransactionManager transactionManager) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.meetingAdmissionRepository = meetingAdmissionRepository;
    this.userRepository = userRepository;
    this.groupMembershipUtil = groupMembershipUtil;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.liveKitService = liveKitService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.meetingRoomControlService = meetingRoomControlService;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> mute(String code, Long userId, MeetingTrackSourceEnum source,
      UserEntity me) {
    List<String> sources = switch (source == null ? MeetingTrackSourceEnum.MICROPHONE : source) {
      case MICROPHONE -> List.of("microphone");
      case CAMERA -> List.of("camera");
      case SCREEN_SHARE -> List.of("screen_share", "screen_share_audio");
    };
    return asHost(code, me, (meeting, session) -> {
      if (!this.meetingAccessUtil.canModerate(roleOf(meeting, me.getId()), roleOf(meeting, userId))) {
        return notHost();
      }
      ParticipantInfo target = findInRoom(session, userId).orElse(null);
      if (target == null) {
        return notInRoom();
      }
      this.meetingRoomControlService.muteTracks(session.getLivekitRoom(), target, sources);
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> muteAll(String code, UserEntity me) {
    return asHost(code, me, (meeting, session) -> {
      this.meetingRoomControlService.muteAllParticipants(session.getLivekitRoom());
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> remove(String code, Long userId, UserEntity me) {
    return asHost(code, me, (meeting, session) -> {
      if (!this.meetingAccessUtil.canRemove(roleOf(meeting, me.getId()), roleOf(meeting, userId))) {
        return notHost();
      }
      ParticipantInfo target = findInRoom(session, userId).orElse(null);
      if (target == null) {
        return notInRoom();
      }
      // Saved before they are disconnected, or their browser could rejoin in between
      this.transaction.executeWithoutResult(status -> {
        saveRemoval(session, userId, me);
        // Host rights open the door whatever the admission says
        demoteCoHost(meeting, userId);
      });
      this.liveKitService.removeParticipant(session.getLivekitRoom(), target.getIdentity());
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> addCoHost(String code, Long userId, UserEntity me) {
    return asOnlyHost(code, me, (meeting, session) -> {
      if (roleOf(meeting, userId) == MeetingRoleEnum.HOST) {
        return ResponseDto.conflict(List.of("The host cannot be a co-host"));
      }
      UserEntity user = this.userRepository.findByIdAndIsDeletedFalse(userId)
          .filter(found -> Boolean.TRUE.equals(found.getIsActive())).orElse(null);
      if (user == null) {
        return ResponseDto.notFound("User not found");
      }

      MeetingParticipantEntity participant = this.meetingParticipantRepository
          .findByMeetingIdAndUserId(meeting.getId(), userId)
          .orElseGet(() -> MeetingParticipantEntity.builder().meeting(meeting).user(user).build());
      participant.setRole(MeetingParticipantRoleEnum.CO_HOST);
      this.meetingParticipantRepository.save(participant);
      applyRoleInRoom(meeting, session, userId, MeetingRoleEnum.CO_HOST);
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> removeCoHost(String code, Long userId, UserEntity me) {
    return asOnlyHost(code, me, (meeting, session) -> {
      if (meeting.getGroup() != null && this.groupMembershipUtil.isManager(meeting.getGroup().getId(), userId)) {
        return ResponseDto.conflict(List.of("Owners and teachers of the group are always co-hosts"));
      }
      demoteCoHost(meeting, userId);
      // Also when they were not a co-host, so that a retry repairs a room LiveKit failed to update
      MeetingRoleEnum role = roleOf(meeting, userId);
      if (role == MeetingRoleEnum.PARTICIPANT) {
        applyRoleInRoom(meeting, session, userId, role);
      }
      return ResponseDto.success(null);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> setHand(String code, boolean raised, UserEntity me) {
    return inLiveMeeting(code, (meeting, session) -> updateHand(session, me.getId(), raised));
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> lowerHand(String code, Long userId, UserEntity me) {
    return asHost(code, me, (meeting, session) -> {
      if (!this.meetingAccessUtil.canModerate(roleOf(meeting, me.getId()), roleOf(meeting, userId))) {
        return notHost();
      }
      return updateHand(session, userId, false);
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> lowerAllHands(String code, UserEntity me) {
    return asHost(code, me, (meeting, session) -> {
      MeetingRoleEnum myRole = roleOf(meeting, me.getId());
      this.liveKitService.listParticipants(session.getLivekitRoom()).stream()
          .filter(participant -> LiveKitIdentityUtil.isPerson(participant.getIdentity()))
          .filter(participant -> this.meetingAccessUtil.canModerate(myRole,
              this.meetingRoomStateService.roleOf(participant)))
          .forEach(participant -> this.meetingRoomStateService.updateHand(session.getLivekitRoom(), participant,
              false));
      return ResponseDto.success(null);
    });
  }

  private ResponseEntity<ResponseDto<Object>> updateHand(MeetingSessionEntity session, Long userId, boolean raised) {
    ParticipantInfo participant = findInRoom(session, userId).orElse(null);
    if (participant == null) {
      return notInRoom();
    }
    this.meetingRoomStateService.updateHand(session.getLivekitRoom(), participant, raised);
    return ResponseDto.success(null);
  }

  private void saveRemoval(MeetingSessionEntity session, Long userId, UserEntity me) {
    MeetingAdmissionEntity admission = this.meetingAdmissionRepository
        .lockBySessionIdAndUserId(session.getId(), userId)
        .orElseGet(() -> MeetingAdmissionEntity.builder().session(session)
            .user(this.userRepository.getReferenceById(userId)).build());
    admission.setStatus(MeetingAdmissionStatusEnum.REMOVED);
    admission.setResolvedAt(this.meetingTimeUtil.now());
    admission.setResolvedBy(me);
    this.meetingAdmissionRepository.save(admission);
  }

  /**
   * An invitee is still trusted, unlike someone without a row.
   */
  private void demoteCoHost(MeetingEntity meeting, Long userId) {
    this.meetingParticipantRepository.findByMeetingIdAndUserId(meeting.getId(), userId)
        .filter(participant -> participant.getRole() == MeetingParticipantRoleEnum.CO_HOST)
        .ifPresent(participant -> {
          participant.setRole(MeetingParticipantRoleEnum.INVITEE);
          this.meetingParticipantRepository.save(participant);
        });
  }

  private void applyRoleInRoom(MeetingEntity meeting, MeetingSessionEntity session, Long userId,
      MeetingRoleEnum role) {
    findInRoom(session, userId).ifPresent(participant -> this.meetingRoomControlService.applyRole(meeting,
        session.getLivekitRoom(), participant, role));
  }

  private Optional<ParticipantInfo> findInRoom(MeetingSessionEntity session, Long userId) {
    return this.liveKitService.getParticipant(session.getLivekitRoom(), LiveKitIdentityUtil.identityOf(userId));
  }

  private MeetingRoleEnum roleOf(MeetingEntity meeting, Long userId) {
    return this.meetingAccessUtil.resolveRole(meeting, userId);
  }

  private ResponseEntity<ResponseDto<Object>> asHost(String code, UserEntity me, LiveMeetingAction action) {
    return inLiveMeeting(code, meeting -> this.meetingAccessUtil.hasHostRights(roleOf(meeting, me.getId())), action);
  }

  private ResponseEntity<ResponseDto<Object>> asOnlyHost(String code, UserEntity me, LiveMeetingAction action) {
    return inLiveMeeting(code, meeting -> roleOf(meeting, me.getId()) == MeetingRoleEnum.HOST, action);
  }

  private ResponseEntity<ResponseDto<Object>> inLiveMeeting(String code, LiveMeetingAction action) {
    return inLiveMeeting(code, meeting -> true, action);
  }

  private ResponseEntity<ResponseDto<Object>> inLiveMeeting(String code, Predicate<MeetingEntity> allowed,
      LiveMeetingAction action) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!allowed.test(meeting)) {
      return notHost();
    }
    MeetingSessionEntity session = this.meetingSessionRepository
        .findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    return action.apply(meeting, session);
  }

  private static ResponseEntity<ResponseDto<Object>> notHost() {
    return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
  }

  private static ResponseEntity<ResponseDto<Object>> notInRoom() {
    return ResponseDto.conflict(List.of(MeetingErrorCode.PARTICIPANT_NOT_IN_ROOM));
  }

  @FunctionalInterface
  private interface LiveMeetingAction {
    ResponseEntity<ResponseDto<Object>> apply(MeetingEntity meeting, MeetingSessionEntity session);
  }
}
