package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * What an admin can hide, delete and restore.
 */
@MappedSuperclass
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public abstract class ModeratedEntity extends BaseEntity {
  // False: hidden (or, for a user, locked)
  @Column(name = "is_active", nullable = false)
  @Builder.Default
  private Boolean isActive = true;

  @Column(name = "is_deleted")
  @Builder.Default
  private Boolean isDeleted = false;

  // Both are null when the owner deleted it: only what an admin deleted can be restored
  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  @Column(name = "deleted_by_account_id")
  private Long deletedByAccountId;

  public void deleteByAdmin(Long accountId, LocalDateTime now) {
    this.isDeleted = true;
    this.deletedAt = now;
    this.deletedByAccountId = accountId;
  }

  public void restore() {
    this.isDeleted = false;
    this.deletedAt = null;
    this.deletedByAccountId = null;
  }
}
