package com.eduSocialMedia.services;

/**
 * Ends the locks whose time is up.
 */
public interface UserLockService {
  /** True when the user was unlocked by this call. */
  boolean unlockExpired(Long userId);

  void unlockAllExpired();
}
