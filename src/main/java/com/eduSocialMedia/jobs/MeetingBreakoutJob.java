package com.eduSocialMedia.jobs;

import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.services.MeetingBreakoutService;

import lombok.extern.slf4j.Slf4j;

/**
 * Closes breakout rooms whose time is up, for when the timer set at their opening was lost by a restart.
 */
@Slf4j
@Component
public class MeetingBreakoutJob {
  private final MeetingBreakoutService meetingBreakoutService;

  MeetingBreakoutJob(MeetingBreakoutService meetingBreakoutService) {
    this.meetingBreakoutService = meetingBreakoutService;
  }

  @Scheduled(initialDelay = 30, fixedDelay = 30, timeUnit = TimeUnit.SECONDS)
  public void run() {
    try {
      this.meetingBreakoutService.closeDue();
    } catch (LiveKitException ex) {
      log.warn("Skipped checking the breakout rooms: {}", ex.getMessage());
    }
  }
}
