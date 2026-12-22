package com.eduSocialMedia.services.impls;

import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.events.MeetingSessionEndedEvent;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class MeetingSessionLifecycleServiceImpl implements MeetingSessionLifecycleService {
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAttendanceRepository meetingAttendanceRepository;
  private final LiveKitService liveKitService;
  private final MeetingTimeUtil meetingTimeUtil;
  private final ApplicationEventPublisher eventPublisher;
  // Used instead of @Transactional because endActiveSession calls endSession on this same object
  private final TransactionTemplate transaction;

  MeetingSessionLifecycleServiceImpl(MeetingSessionRepository meetingSessionRepository,
      MeetingAttendanceRepository meetingAttendanceRepository, LiveKitService liveKitService,
      MeetingTimeUtil meetingTimeUtil, ApplicationEventPublisher eventPublisher,
      PlatformTransactionManager transactionManager) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAttendanceRepository = meetingAttendanceRepository;
    this.liveKitService = liveKitService;
    this.meetingTimeUtil = meetingTimeUtil;
    this.eventPublisher = eventPublisher;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  @Override
  public void endSession(MeetingSessionEntity session, LocalDateTime endedAt) {
    this.transaction.executeWithoutResult(status -> {
      if (this.meetingSessionRepository.markEnded(session.getId(), endedAt) == 0) {
        return;
      }
      session.setEndedAt(endedAt);

      for (MeetingAttendanceEntity attendance : this.meetingAttendanceRepository
          .findAllBySessionIdAndLeftAtIsNull(session.getId())) {
        closeAttendance(attendance, endedAt);
      }
      this.eventPublisher.publishEvent(new MeetingSessionEndedEvent(session.getId(), session.getMeeting().getId()));
    });
  }

  @Override
  public boolean endActiveSession(MeetingEntity meeting) {
    MeetingSessionEntity session = this.meetingSessionRepository
        .findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
    if (session == null) {
      return false;
    }
    this.liveKitService.deleteRoom(session.getLivekitRoom());
    endSession(session, this.meetingTimeUtil.now());
    return true;
  }

  private void closeAttendance(MeetingAttendanceEntity attendance, LocalDateTime endedAt) {
    // The two times can come from different clocks: never store a negative duration
    LocalDateTime leftAt = endedAt.isBefore(attendance.getJoinedAt()) ? attendance.getJoinedAt() : endedAt;
    attendance.setLeftAt(leftAt);
    attendance.setDurationSeconds((int) Duration.between(attendance.getJoinedAt(), leftAt).toSeconds());
    this.meetingAttendanceRepository.save(attendance);
  }
}
