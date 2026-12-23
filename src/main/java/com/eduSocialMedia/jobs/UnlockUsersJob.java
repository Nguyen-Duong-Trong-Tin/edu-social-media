package com.eduSocialMedia.jobs;

import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.services.UserLockService;

/**
 * Unlocks users whose lock has expired. Those who log in earlier are unlocked right then.
 */
@Component
public class UnlockUsersJob {
  private final UserLockService userLockService;

  UnlockUsersJob(UserLockService userLockService) {
    this.userLockService = userLockService;
  }

  @Scheduled(initialDelay = 1, fixedDelay = 5, timeUnit = TimeUnit.MINUTES)
  public void run() {
    this.userLockService.unlockAllExpired();
  }
}
