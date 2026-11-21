package com.eduSocialMedia.utils;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public final class TransactionUtil {
  private TransactionUtil() {
  }

  /**
   * Runs the action once the current transaction commits, or right away when there is none.
   * Used to evict caches: evicting before commit would let a concurrent request re-cache stale data.
   */
  public static void runAfterCommit(Runnable action) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      action.run();
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override
      public void afterCommit() {
        action.run();
      }
    });
  }
}
