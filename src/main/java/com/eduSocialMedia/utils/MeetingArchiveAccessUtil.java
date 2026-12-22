package com.eduSocialMedia.utils;

import java.util.Set;
import java.util.function.Predicate;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

/**
 * Who may look at what a meeting leaves behind, such as its recordings.
 */
@Component
public class MeetingArchiveAccessUtil {
  private final MeetingAccessUtil meetingAccessUtil;
  private final GroupMembershipUtil groupMembershipUtil;
  private final MeetingAttendanceRepository meetingAttendanceRepository;

  public MeetingArchiveAccessUtil(MeetingAccessUtil meetingAccessUtil, GroupMembershipUtil groupMembershipUtil,
      MeetingAttendanceRepository meetingAttendanceRepository) {
    this.meetingAccessUtil = meetingAccessUtil;
    this.groupMembershipUtil = groupMembershipUtil;
    this.meetingAttendanceRepository = meetingAttendanceRepository;
  }

  /**
   * Tells for a session id whether the user may see what was kept of that session, or null when they may not see
   * any session: all of them for hosts, members of the meeting's group and invitees of a personal meeting, only
   * those they attended for other people in a personal meeting.
   */
  public Predicate<Long> findViewableSessions(MeetingEntity meeting, Long userId) {
    boolean canViewAll = meeting.getGroup() == null
        ? this.meetingAccessUtil.isTrusted(meeting, userId)
        : this.meetingAccessUtil.hasHostRights(meeting, userId)
            || this.groupMembershipUtil.isMember(meeting.getGroup().getId(), userId);
    if (canViewAll) {
      return sessionId -> true;
    }
    if (meeting.getGroup() != null) {
      return null;
    }
    Set<Long> attended = this.meetingAttendanceRepository.findSessionIds(meeting.getId(), userId);
    return attended.isEmpty() ? null : attended::contains;
  }

  /**
   * For what was said in a session, which is more private than its recordings.
   */
  public boolean isHostOrAttendee(MeetingEntity meeting, Long sessionId, Long userId) {
    return this.meetingAccessUtil.hasHostRights(meeting, userId)
        || this.meetingAttendanceRepository.existsBySessionIdAndUserId(sessionId, userId);
  }

  public boolean canView(MeetingEntity meeting, Long sessionId, Long userId) {
    Predicate<Long> viewable = findViewableSessions(meeting, userId);
    return viewable != null && viewable.test(sessionId);
  }
}
