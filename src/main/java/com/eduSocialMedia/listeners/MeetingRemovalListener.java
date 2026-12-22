package com.eduSocialMedia.listeners;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.events.MeetingGuestJoinedEvent;
import com.eduSocialMedia.events.MeetingParticipantJoinedEvent;
import com.eduSocialMedia.repositories.MeetingGuestRequestRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.TransactionUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * Removes again whoever comes back after being removed. Their join token stays valid for up to 10 minutes: a
 * self-hosted LiveKit ignores the request to revoke tokens (checked with version 1.14.1).
 */
@Slf4j
@Component
public class MeetingRemovalListener {
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingGuestRequestRepository guestRequestRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final LiveKitService liveKitService;

  MeetingRemovalListener(MeetingSessionRepository meetingSessionRepository,
      MeetingGuestRequestRepository guestRequestRepository, MeetingAccessUtil meetingAccessUtil,
      LiveKitService liveKitService) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.guestRequestRepository = guestRequestRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.liveKitService = liveKitService;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
  public void onParticipantJoined(MeetingParticipantJoinedEvent event) {
    MeetingSessionEntity session = this.meetingSessionRepository.findById(event.sessionId()).orElseThrow();
    if (!this.meetingAccessUtil.isRefused(session.getMeeting(), event.userId(), event.sessionId())) {
      return;
    }
    log.info("User {} came back to session {} after being removed", event.userId(), event.sessionId());
    String roomName = session.getLivekitRoom();
    TransactionUtil.runAfterCommit(() -> this.liveKitService.removeParticipant(roomName,
        LiveKitIdentityUtil.identityOf(event.userId())));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onGuestJoined(MeetingGuestJoinedEvent event) {
    if (this.guestRequestRepository.existsByIdAndStatus(event.guestRequestId(), MeetingAdmissionStatusEnum.REMOVED)) {
      log.info("Guest {} came back to {} after being removed", event.guestRequestId(), event.livekitRoom());
      this.liveKitService.removeParticipant(event.livekitRoom(),
          LiveKitIdentityUtil.identityOfGuest(event.guestRequestId()));
    }
  }
}
