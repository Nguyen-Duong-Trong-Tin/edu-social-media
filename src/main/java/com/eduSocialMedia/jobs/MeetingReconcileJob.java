package com.eduSocialMedia.jobs;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.Room;
import lombok.extern.slf4j.Slf4j;

/**
 * Repairs what lost webhooks leave behind: sessions whose room is gone, attendances never closed and recordings that
 * look like they are still running.
 */
@Slf4j
@Component
public class MeetingReconcileJob {
  private static final int INTERVAL_MINUTES = 2;
  // The room of a younger session may still be being created
  private static final int MIN_SESSION_AGE_MINUTES = 2;

  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingBreakoutRoomRepository breakoutRoomRepository;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final MeetingRecordingService meetingRecordingService;
  private final LiveKitService liveKitService;
  private final MeetingTimeUtil meetingTimeUtil;

  MeetingReconcileJob(MeetingSessionRepository meetingSessionRepository,
      MeetingBreakoutRoomRepository breakoutRoomRepository,
      MeetingSessionLifecycleService meetingSessionLifecycleService,
      MeetingRecordingService meetingRecordingService, LiveKitService liveKitService,
      MeetingTimeUtil meetingTimeUtil) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.breakoutRoomRepository = breakoutRoomRepository;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.meetingRecordingService = meetingRecordingService;
    this.liveKitService = liveKitService;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Scheduled(initialDelay = INTERVAL_MINUTES, fixedDelay = INTERVAL_MINUTES, timeUnit = TimeUnit.MINUTES)
  public void run() {
    try {
      endSessionsWithoutRoom();
      this.meetingRecordingService.refreshUnfinished();
    } catch (LiveKitException ex) {
      log.warn("Skipped checking the running meeting sessions and recordings: {}", ex.getMessage());
    }
    this.meetingSessionLifecycleService.closeLeftoverAttendances();
  }

  private void endSessionsWithoutRoom() {
    LocalDateTime now = this.meetingTimeUtil.now();
    List<MeetingSessionEntity> sessions = this.meetingSessionRepository.findAllByEndedAtIsNull().stream()
        .filter(session -> session.getStartedAt().isBefore(now.minusMinutes(MIN_SESSION_AGE_MINUTES)))
        .toList();
    if (sessions.isEmpty()) {
      return;
    }

    Set<String> rooms = this.liveKitService.listRooms().stream().map(Room::getName).collect(Collectors.toSet());
    for (MeetingSessionEntity session : sessions) {
      // The main room may be gone while everybody is in a breakout room
      if (!rooms.contains(session.getLivekitRoom())
          && !this.breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(session.getId())) {
        log.info("Ending meeting session {}: its room {} is gone", session.getId(), session.getLivekitRoom());
        this.meetingSessionLifecycleService.endSession(session, now);
      }
    }
  }
}
