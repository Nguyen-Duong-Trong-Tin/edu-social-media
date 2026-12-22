package com.eduSocialMedia.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.events.MeetingSessionStartedEvent;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.utils.MeetingCodeUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class MeetingSessionWriter {
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingCodeUtil meetingCodeUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final ApplicationEventPublisher eventPublisher;
  // Not @Transactional(REQUIRES_NEW): PostgreSQL refuses every query in a transaction after a constraint
  // violation, so the session of the other caller has to be read once this one has rolled back
  private final TransactionTemplate newTransaction;

  public MeetingSessionWriter(MeetingSessionRepository meetingSessionRepository, MeetingCodeUtil meetingCodeUtil,
      MeetingTimeUtil meetingTimeUtil, ApplicationEventPublisher eventPublisher,
      PlatformTransactionManager transactionManager) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingCodeUtil = meetingCodeUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.eventPublisher = eventPublisher;
    this.newTransaction = new TransactionTemplate(transactionManager);
    this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  /**
   * Starts a session, or returns the running one when someone else started it at the same moment.
   */
  public MeetingSessionEntity createSession(MeetingEntity meeting, UserEntity startedBy) {
    try {
      return this.newTransaction.execute(status -> {
        MeetingSessionEntity session = this.meetingSessionRepository.saveAndFlush(MeetingSessionEntity.builder()
            .meeting(meeting)
            .livekitRoom(meeting.getCode() + "-" + this.meetingCodeUtil.randomRoomSuffix())
            .startedBy(startedBy)
            .startedAt(this.meetingTimeUtil.now())
            .build());
        this.eventPublisher.publishEvent(
            new MeetingSessionStartedEvent(session.getId(), meeting.getId(), startedBy.getId()));
        return session;
      });
    } catch (DataIntegrityViolationException ex) {
      return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId())
          .orElseThrow(() -> ex);
    }
  }
}
