package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "users")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class UserEntity extends ModeratedEntity {
  @Column(name = "full_name", nullable = false, length = 100)
  private String fullName;

  @Column(name = "slug", nullable = false, unique = true, length = 100)
  private String slug;

  @Column(nullable = false, unique = true)
  private String email;

  @Column(nullable = false)
  private String password;

  @Column(columnDefinition = "TEXT")
  private String avatar;

  @Column(name = "cover_photo", columnDefinition = "TEXT")
  private String coverPhoto;

  @Column(columnDefinition = "TEXT")
  private String bio;

  @Column(name = "token_version", nullable = false)
  @Builder.Default
  private Integer tokenVersion = 0;

  // Why and until when an admin locked the user. Null while isActive is true
  @Column(name = "locked_reason", length = 500)
  private String lockedReason;

  @Column(name = "locked_at")
  private LocalDateTime lockedAt;

  // Null: until an admin unlocks the user
  @Column(name = "locked_until")
  private LocalDateTime lockedUntil;

  @Column(name = "locked_by_account_id")
  private Long lockedByAccountId;

  public void lock(String reason, LocalDateTime now, LocalDateTime until, Long accountId) {
    setIsActive(false);
    this.lockedReason = reason;
    this.lockedAt = now;
    this.lockedUntil = until;
    this.lockedByAccountId = accountId;
  }

  public void unlock() {
    setIsActive(true);
    this.lockedReason = null;
    this.lockedAt = null;
    this.lockedUntil = null;
    this.lockedByAccountId = null;
  }

  @OneToMany(mappedBy = "user")
  private List<UserArticleEntity> userArticles;

  @OneToMany(mappedBy = "user")
  private List<GroupTaskSubmissionEntity> groupTaskSubmissions;

  @OneToMany(mappedBy = "user")
  private List<ChatMessageEntity> chatMessages;
}
