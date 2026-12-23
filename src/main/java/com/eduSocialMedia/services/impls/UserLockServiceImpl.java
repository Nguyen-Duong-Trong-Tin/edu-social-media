package com.eduSocialMedia.services.impls;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.UserLockService;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class UserLockServiceImpl implements UserLockService {
  private final UserRepository userRepository;
  private final AuditLogService auditLogService;
  private final TokenVersionUtil tokenVersionUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final TransactionTemplate transactionTemplate;

  UserLockServiceImpl(UserRepository userRepository, AuditLogService auditLogService,
      TokenVersionUtil tokenVersionUtil, MeetingTimeUtil meetingTimeUtil, TransactionTemplate transactionTemplate) {
    this.userRepository = userRepository;
    this.auditLogService = auditLogService;
    this.tokenVersionUtil = tokenVersionUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.transactionTemplate = transactionTemplate;
  }

  @Override
  @Transactional
  public boolean unlockExpired(Long userId) {
    if (this.userRepository.unlockExpired(userId, this.meetingTimeUtil.now()) == 0) {
      return false;
    }
    UserEntity user = this.userRepository.findById(userId).orElseThrow();
    this.tokenVersionUtil.evict(user);
    this.auditLogService.recordSystem(AuditActionEnum.UNLOCK, AuditTargetEnum.USER, userId, user.getFullName(),
        "Hết hạn khoá");
    return true;
  }

  // Each in its own transaction: one that fails does not keep the others locked
  @Override
  public void unlockAllExpired() {
    for (Long userId : this.userRepository.findIdsWithExpiredLock(this.meetingTimeUtil.now())) {
      try {
        this.transactionTemplate.executeWithoutResult(status -> unlockExpired(userId));
      } catch (RuntimeException ex) {
        log.warn("Could not unlock user {}", userId, ex);
      }
    }
  }
}
