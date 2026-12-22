package com.eduSocialMedia.listeners;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.eduSocialMedia.enums.MeetingNotesStatusEnum;
import com.eduSocialMedia.events.MeetingSessionEndedEvent;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.services.MeetingNotesService;

@Component
public class MeetingNotesListener {
  private final MeetingNotesRepository meetingNotesRepository;
  private final MeetingNotesService meetingNotesService;

  MeetingNotesListener(MeetingNotesRepository meetingNotesRepository, MeetingNotesService meetingNotesService) {
    this.meetingNotesRepository = meetingNotesRepository;
    this.meetingNotesService = meetingNotesService;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onSessionEnded(MeetingSessionEndedEvent event) {
    this.meetingNotesRepository.findBySessionId(event.sessionId())
        .filter(notes -> notes.getStatus() == MeetingNotesStatusEnum.PENDING)
        .ifPresent(notes -> this.meetingNotesService.schedule(notes.getSession()));
  }
}
