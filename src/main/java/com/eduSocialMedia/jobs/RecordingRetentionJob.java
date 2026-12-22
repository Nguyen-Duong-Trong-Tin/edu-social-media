package com.eduSocialMedia.jobs;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * Deletes recordings older than meeting.recording_retention_days, also those of deleted meetings.
 */
@Slf4j
@Component
public class RecordingRetentionJob {
  // A failed video may still have a sound file
  private static final List<MeetingRecordingStatusEnum> FINISHED = List.of(MeetingRecordingStatusEnum.READY,
      MeetingRecordingStatusEnum.FAILED);

  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingRecordingService meetingRecordingService;
  private final MeetingTimeUtil meetingTimeUtil;
  private final int retentionDays;

  RecordingRetentionJob(MeetingRecordingRepository meetingRecordingRepository,
      MeetingRecordingService meetingRecordingService, MeetingTimeUtil meetingTimeUtil,
      @Value("${meeting.recording_retention_days}") int retentionDays) {
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.meetingRecordingService = meetingRecordingService;
    this.meetingTimeUtil = meetingTimeUtil;
    this.retentionDays = retentionDays;
  }

  @Scheduled(cron = "0 0 3 * * *", zone = "${meeting.timezone}")
  public void run() {
    if (this.retentionDays <= 0) {
      return;
    }
    List<MeetingRecordingEntity> recordings = this.meetingRecordingRepository
        .findAllByIsDeletedFalseAndStatusInAndCreatedAtBefore(FINISHED,
            this.meetingTimeUtil.now().minusDays(this.retentionDays));
    int deleted = 0;
    for (MeetingRecordingEntity recording : recordings) {
      try {
        this.meetingRecordingService.delete(recording);
        deleted++;
      } catch (RuntimeException ex) {
        // Tried again the next night
        log.warn("Could not delete old recording {}: {}", recording.getId(), ex.getMessage());
      }
    }
    if (!recordings.isEmpty()) {
      log.info("Deleted {} of {} recordings older than {} days", deleted, recordings.size(), this.retentionDays);
    }
  }
}
