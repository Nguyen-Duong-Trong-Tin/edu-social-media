package com.eduSocialMedia.jobs;

import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.services.MeetingNotesService;

/**
 * Makes the notes that could not be made right after their session.
 */
@Component
public class MeetingNotesJob {
  private final MeetingNotesService meetingNotesService;

  MeetingNotesJob(MeetingNotesService meetingNotesService) {
    this.meetingNotesService = meetingNotesService;
  }

  @Scheduled(initialDelay = 30, fixedDelay = 60, timeUnit = TimeUnit.SECONDS)
  public void run() {
    this.meetingNotesService.resumeUnfinished();
  }
}
