package com.eduSocialMedia.listeners;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.eduSocialMedia.events.MeetingSessionEndedEvent;
import com.eduSocialMedia.services.MeetingBreakoutService;

@Component
public class MeetingBreakoutListener {
  private final MeetingBreakoutService meetingBreakoutService;

  MeetingBreakoutListener(MeetingBreakoutService meetingBreakoutService) {
    this.meetingBreakoutService = meetingBreakoutService;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onSessionEnded(MeetingSessionEndedEvent event) {
    this.meetingBreakoutService.deleteAll(event.sessionId());
  }
}
