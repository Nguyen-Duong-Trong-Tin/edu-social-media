package com.eduSocialMedia.services;

import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.utils.AuditChanges;

/**
 * Writes down what admins do. Every method but recordDone must be called in the transaction that does it, so
 * that both are saved or neither is. Never pass a password or a token.
 */
public interface AuditLogService {
  /**
   * @param detail the reason, or what changed; may be null
   */
  void record(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel, String detail);

  /**
   * Records an update by the names of the changed fields, or as HIDE or SHOW when it does nothing else. Records
   * nothing when nothing changed.
   */
  void recordUpdate(AuditTargetEnum type, Long targetId, String targetLabel, AuditChanges changes);

  /**
   * For work that calls another server, which must not hold a transaction: call it right after, outside of one.
   */
  void recordDone(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel, String detail);

  /**
   * For jobs, which have no account.
   */
  void recordSystem(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel, String detail);
}
