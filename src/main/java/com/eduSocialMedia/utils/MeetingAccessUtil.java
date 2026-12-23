package com.eduSocialMedia.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

/**
 * Who a user is in a meeting, how they may enter it and what they may publish.
 */
@Component
public class MeetingAccessUtil {
  // After this many requests in a session, a denied or removed user cannot ask again
  private static final int MAX_JOIN_REQUESTS = 3;

  private final MeetingParticipantRepository meetingParticipantRepository;
  private final MeetingAdmissionRepository meetingAdmissionRepository;
  private final GroupMembershipUtil groupMembershipUtil;

  public MeetingAccessUtil(MeetingParticipantRepository meetingParticipantRepository,
      MeetingAdmissionRepository meetingAdmissionRepository, GroupMembershipUtil groupMembershipUtil) {
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.meetingAdmissionRepository = meetingAdmissionRepository;
    this.groupMembershipUtil = groupMembershipUtil;
  }

  public MeetingRoleEnum resolveRole(MeetingEntity meeting, Long userId) {
    if (meeting.getHost().getId().equals(userId)) {
      return MeetingRoleEnum.HOST;
    }

    boolean isCoHost = hasParticipantRole(meeting, userId, MeetingParticipantRoleEnum.CO_HOST)
        || (meeting.getGroup() != null && this.groupMembershipUtil.isManager(meeting.getGroup().getId(), userId));
    return isCoHost ? MeetingRoleEnum.CO_HOST : MeetingRoleEnum.PARTICIPANT;
  }

  public boolean hasHostRights(MeetingEntity meeting, Long userId) {
    return hasHostRights(resolveRole(meeting, userId));
  }

  /**
   * Whether actor may mute target or lower their hand. Nobody but the host acts on the host.
   */
  public boolean canModerate(MeetingRoleEnum actor, MeetingRoleEnum target) {
    return hasHostRights(actor) && (target != MeetingRoleEnum.HOST || actor == MeetingRoleEnum.HOST);
  }

  /**
   * Whether actor may remove target from the call: co-hosts only remove participants, the host is never removed.
   */
  public boolean canRemove(MeetingRoleEnum actor, MeetingRoleEnum target) {
    return switch (target) {
      case HOST -> false;
      case CO_HOST -> actor == MeetingRoleEnum.HOST;
      case PARTICIPANT -> hasHostRights(actor);
    };
  }

  public boolean isTrusted(MeetingEntity meeting, Long userId) {
    return hasHostRights(meeting, userId) || isInviteeOrGroupMember(meeting, userId);
  }

  /**
   * Whether a host denied or removed the user in this session and nobody has let them in since.
   */
  public boolean isRefused(MeetingEntity meeting, Long userId, Long sessionId) {
    MeetingAdmissionEntity admission = this.meetingAdmissionRepository.findBySessionIdAndUserId(sessionId, userId)
        .orElse(null);
    return admission != null
        && admission.getStatus() != MeetingAdmissionStatusEnum.ADMITTED
        && (admission.getStatus() != MeetingAdmissionStatusEnum.PENDING || admission.getResolvedAt() != null)
        && !hasHostRights(meeting, userId);
  }

  /**
   * The order of the checks matters: the first one that applies decides.
   */
  public MeetingJoinModeEnum resolveJoinMode(MeetingEntity meeting, Long userId,
      MeetingSessionEntity activeSessionOrNull) {
    // Not even its hosts start a meeting of a group that an admin hid or deleted
    if (activeSessionOrNull == null && meeting.getGroup() != null
        && (!Boolean.TRUE.equals(meeting.getGroup().getIsActive())
            || Boolean.TRUE.equals(meeting.getGroup().getIsDeleted()))) {
      return MeetingJoinModeEnum.DENIED;
    }
    if (hasHostRights(meeting, userId)) {
      return MeetingJoinModeEnum.DIRECT;
    }

    if (activeSessionOrNull != null) {
      MeetingAdmissionEntity admission = this.meetingAdmissionRepository
          .findBySessionIdAndUserId(activeSessionOrNull.getId(), userId).orElse(null);
      MeetingAdmissionStatusEnum status = admission == null ? null : admission.getStatus();

      if (status == MeetingAdmissionStatusEnum.ADMITTED) {
        return MeetingJoinModeEnum.DIRECT;
      }
      // Without this, a removed group member or invitee could walk back in just by asking
      if (status == MeetingAdmissionStatusEnum.PENDING && admission.getResolvedAt() != null) {
        return meeting.getAccessType() == MeetingAccessTypeEnum.RESTRICTED ? MeetingJoinModeEnum.DENIED
            : MeetingJoinModeEnum.ASK;
      }
      if (status == MeetingAdmissionStatusEnum.REMOVED || status == MeetingAdmissionStatusEnum.DENIED) {
        boolean canAskAgain = meeting.getAccessType() != MeetingAccessTypeEnum.RESTRICTED
            && admission.getRequestCount() < MAX_JOIN_REQUESTS;
        return canAskAgain ? MeetingJoinModeEnum.ASK : MeetingJoinModeEnum.DENIED;
      }
    } else if (Boolean.TRUE.equals(meeting.getHostMustJoinFirst())) {
      return MeetingJoinModeEnum.WAIT_FOR_HOST;
    }

    if (meeting.getAccessType() == MeetingAccessTypeEnum.OPEN || isInviteeOrGroupMember(meeting, userId)) {
      return MeetingJoinModeEnum.DIRECT;
    }
    if (meeting.getAccessType() == MeetingAccessTypeEnum.RESTRICTED) {
      return MeetingJoinModeEnum.DENIED;
    }
    // Nobody can approve a request before the session starts
    return activeSessionOrNull == null ? MeetingJoinModeEnum.WAIT_FOR_HOST : MeetingJoinModeEnum.ASK;
  }

  /**
   * Host, co-hosts and the group's owners and teachers, without duplicates.
   */
  public List<Long> findHostUserIds(MeetingEntity meeting) {
    Set<Long> userIds = new LinkedHashSet<>();
    userIds.add(meeting.getHost().getId());
    addUserIds(userIds, this.meetingParticipantRepository.findAllByMeetingIdAndRole(meeting.getId(),
        MeetingParticipantRoleEnum.CO_HOST));
    if (meeting.getGroup() != null) {
      userIds.addAll(this.groupMembershipUtil.findManagerIds(meeting.getGroup().getId()));
    }
    return List.copyOf(userIds);
  }

  /**
   * Who is told about the meeting: approved members of its group, or host, co-hosts and invitees when personal.
   */
  public List<Long> findAudienceUserIds(MeetingEntity meeting) {
    if (meeting.getGroup() != null) {
      return this.groupMembershipUtil.findMemberIds(meeting.getGroup().getId());
    }

    Set<Long> userIds = new LinkedHashSet<>();
    userIds.add(meeting.getHost().getId());
    addUserIds(userIds, this.meetingParticipantRepository.findAllByMeetingId(meeting.getId()));
    return List.copyOf(userIds);
  }

  /**
   * LiveKit track sources the role may publish. Empty means the user can only watch.
   */
  public List<String> publishSources(MeetingEntity meeting, MeetingRoleEnum role) {
    boolean isHost = hasHostRights(role);
    List<String> sources = new ArrayList<>();
    if (isHost || Boolean.TRUE.equals(meeting.getAllowCamera())) {
      sources.add("camera");
    }
    if (isHost || Boolean.TRUE.equals(meeting.getAllowMicrophone())) {
      sources.add("microphone");
    }
    if (isHost || Boolean.TRUE.equals(meeting.getAllowScreenShare())) {
      sources.add("screen_share");
      sources.add("screen_share_audio");
    }
    return sources;
  }

  public boolean hasHostRights(MeetingRoleEnum role) {
    return role == MeetingRoleEnum.HOST || role == MeetingRoleEnum.CO_HOST;
  }

  private boolean isInviteeOrGroupMember(MeetingEntity meeting, Long userId) {
    return hasParticipantRole(meeting, userId, MeetingParticipantRoleEnum.INVITEE)
        || (meeting.getGroup() != null && this.groupMembershipUtil.isMember(meeting.getGroup().getId(), userId));
  }

  private boolean hasParticipantRole(MeetingEntity meeting, Long userId, MeetingParticipantRoleEnum role) {
    return this.meetingParticipantRepository.existsByMeetingIdAndUserIdAndRoleIn(meeting.getId(), userId,
        List.of(role));
  }

  private void addUserIds(Set<Long> userIds, List<MeetingParticipantEntity> participants) {
    participants.forEach(participant -> userIds.add(participant.getUser().getId()));
  }
}
