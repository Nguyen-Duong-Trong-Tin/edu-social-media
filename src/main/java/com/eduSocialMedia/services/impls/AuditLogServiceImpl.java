package com.eduSocialMedia.services.impls;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.AdminAuditLogRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.utils.AuditChanges;
import com.eduSocialMedia.utils.CurrentAccountUtil;

import jakarta.servlet.http.HttpServletRequest;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AuditLogServiceImpl implements AuditLogService {
  private static final String SYSTEM_NAME = "Hệ thống";
  private static final int MAX_LABEL_LENGTH = 255;

  private final AdminAuditLogRepository auditLogRepository;
  private final CurrentAccountUtil currentAccountUtil;
  private final HttpServletRequest request;

  AuditLogServiceImpl(AdminAuditLogRepository auditLogRepository, CurrentAccountUtil currentAccountUtil,
      HttpServletRequest request) {
    this.auditLogRepository = auditLogRepository;
    this.currentAccountUtil = currentAccountUtil;
    this.request = request;
  }

  @Override
  public void record(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel, String detail) {
    AccountEntity account = this.currentAccountUtil.get();
    save(AdminAuditLogEntity.builder().accountId(account.getId()).accountName(account.getFullName())
        .ip(this.request.getRemoteAddr()).build(), action, type, targetId, targetLabel, detail);
  }

  @Override
  public void recordUpdate(AuditTargetEnum type, Long targetId, String targetLabel, AuditChanges changes) {
    if (changes.isEmpty()) {
      return;
    }
    if (changes.isOnlyVisibility()) {
      record(changes.isActive() ? AuditActionEnum.SHOW : AuditActionEnum.HIDE, type, targetId, targetLabel, null);
      return;
    }
    record(AuditActionEnum.UPDATE, type, targetId, targetLabel, String.join(", ", changes.fields()));
  }

  @Override
  @Transactional
  public void recordDone(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel,
      String detail) {
    record(action, type, targetId, targetLabel, detail);
  }

  @Override
  public void recordSystem(AuditActionEnum action, AuditTargetEnum type, Long targetId, String targetLabel,
      String detail) {
    save(AdminAuditLogEntity.builder().accountName(SYSTEM_NAME).build(), action, type, targetId, targetLabel, detail);
  }

  private void save(AdminAuditLogEntity log, AuditActionEnum action, AuditTargetEnum type, Long targetId,
      String targetLabel, String detail) {
    log.setAction(action);
    log.setTargetType(type);
    log.setTargetId(targetId);
    log.setTargetLabel(shorten(targetLabel));
    log.setDetail(detail);
    this.auditLogRepository.save(log);
  }

  // Articles have no title: their label is their text
  private static String shorten(String label) {
    if (label == null) {
      return null;
    }
    String line = label.strip().replaceAll("\\s+", " ");
    return line.length() <= MAX_LABEL_LENGTH ? line : line.substring(0, MAX_LABEL_LENGTH - 1) + "…";
  }
}
