package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.AnnouncementLevelEnum;
import com.eduSocialMedia.enums.AnnouncementStatusEnum;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * A short message to all users, shown while its time lasts. The times are in meeting.timezone, see MeetingTimeUtil.
 */
@Entity
@Table(name = "announcements")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AnnouncementEntity extends BaseEntity {
  @Column(nullable = false, length = 150)
  private String title;

  @Column(nullable = false, length = 1000)
  private String content;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AnnouncementLevelEnum level;

  @Column(name = "starts_at", nullable = false)
  private LocalDateTime startsAt;

  // Null: until somebody hides it
  @Column(name = "ends_at")
  private LocalDateTime endsAt;

  @Column(name = "is_active", nullable = false)
  @Builder.Default
  private Boolean isActive = true;

  @Column(name = "created_by_account_id")
  private Long createdByAccountId;

  public AnnouncementStatusEnum statusAt(LocalDateTime now) {
    if (now.isBefore(this.startsAt)) {
      return AnnouncementStatusEnum.UPCOMING;
    }
    return this.endsAt == null || now.isBefore(this.endsAt) ? AnnouncementStatusEnum.ACTIVE
        : AnnouncementStatusEnum.ENDED;
  }
}
