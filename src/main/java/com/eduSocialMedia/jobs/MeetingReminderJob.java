package com.eduSocialMedia.jobs;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.services.MeetingNotificationService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * Reminds people about 10 minutes before a scheduled meeting.
 */
@Slf4j
@Component
public class MeetingReminderJob {
  private final MeetingRepository meetingRepository;
  private final MeetingNotificationService meetingNotificationService;
  private final MeetingTimeUtil meetingTimeUtil;

  MeetingReminderJob(MeetingRepository meetingRepository, MeetingNotificationService meetingNotificationService,
      MeetingTimeUtil meetingTimeUtil) {
    this.meetingRepository = meetingRepository;
    this.meetingNotificationService = meetingNotificationService;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Scheduled(initialDelay = 10, fixedDelay = 60, timeUnit = TimeUnit.SECONDS)
  public void run() {
    LocalDateTime now = this.meetingTimeUtil.now();
    for (MeetingEntity meeting : this.meetingRepository
        .findAllByIsDeletedFalseAndReminderSentAtIsNullAndScheduledStartAtBetween(now.plusMinutes(9),
            now.plusMinutes(11))) {
      try {
        this.meetingNotificationService.sendReminder(meeting);
      } catch (RuntimeException ex) {
        // The other meetings still get theirs
        log.error("Could not send the reminder of meeting {}", meeting.getId(), ex);
      }
    }
  }
}
