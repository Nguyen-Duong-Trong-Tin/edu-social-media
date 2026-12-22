package com.eduSocialMedia.listeners;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.events.MeetingSessionEndedEvent;
import com.eduSocialMedia.events.MeetingSessionStartedEvent;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

/**
 * Tells users that a meeting started or ended. REQUIRES_NEW because the transaction that published the event has
 * already committed.
 */
@Component
public class MeetingRealtimeListener {
  private final MeetingRepository meetingRepository;
  private final MeetingAdmissionRepository meetingAdmissionRepository;
  private final UserRepository userRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final RealtimeService realtimeService;

  MeetingRealtimeListener(MeetingRepository meetingRepository, MeetingAdmissionRepository meetingAdmissionRepository,
      UserRepository userRepository, MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil,
      RealtimeService realtimeService) {
    this.meetingRepository = meetingRepository;
    this.meetingAdmissionRepository = meetingAdmissionRepository;
    this.userRepository = userRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.realtimeService = realtimeService;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
  public void onSessionStarted(MeetingSessionStartedEvent event) {
    MeetingEntity meeting = this.meetingRepository.findById(event.meetingId()).orElseThrow();
    List<Long> userIds = this.meetingAccessUtil.findAudienceUserIds(meeting).stream()
        .filter(userId -> !userId.equals(event.startedByUserId()))
        .toList();
    if (userIds.isEmpty()) {
      return;
    }

    GroupEntity group = meeting.getGroup();
    String startedByName = this.userRepository.findById(event.startedByUserId()).map(UserEntity::getFullName)
        .orElse(null);
    this.realtimeService.sendToUsers(userIds, RealtimeEventDto.of(RealtimeEventType.MEETING_STARTED,
        meeting.getCode(), new MeetingEventData.Started(meeting.getTitle(), group == null ? null : group.getId(),
            group == null ? null : group.getName(), startedByName, event.sessionId()),
        this.meetingTimeUtil.now()));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onSessionEnded(MeetingSessionEndedEvent event) {
    List<MeetingAdmissionEntity> waiting = this.meetingAdmissionRepository
        .lockAllBySessionIdAndStatus(event.sessionId(), MeetingAdmissionStatusEnum.PENDING);
    if (waiting.isEmpty()) {
      return;
    }

    LocalDateTime now = this.meetingTimeUtil.now();
    waiting.forEach(admission -> {
      admission.setStatus(MeetingAdmissionStatusEnum.DENIED);
      admission.setResolvedAt(now);
    });
    // findById, not a "not deleted" query: deleting a meeting ends its session too
    MeetingEntity meeting = this.meetingRepository.findById(event.meetingId()).orElseThrow();
    this.realtimeService.sendToUsers(waiting.stream().map(admission -> admission.getUser().getId()).toList(),
        RealtimeEventDto.of(RealtimeEventType.MEETING_ENDED, meeting.getCode(),
            new MeetingEventData.Ended(meeting.getTitle()), now));
  }
}
