package com.eduSocialMedia.utils;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.repositories.entities.ModeratedEntity;

/**
 * Marks what the current admin deletes, so that it can be found and restored later. The caller saves the entity.
 */
@Component
public class AdminDeletionUtil {
  private final CurrentAccountUtil currentAccountUtil;
  private final MeetingTimeUtil meetingTimeUtil;

  public AdminDeletionUtil(CurrentAccountUtil currentAccountUtil, MeetingTimeUtil meetingTimeUtil) {
    this.currentAccountUtil = currentAccountUtil;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  public void markDeleted(ModeratedEntity entity) {
    entity.deleteByAdmin(this.currentAccountUtil.get().getId(), this.meetingTimeUtil.now());
  }
}
