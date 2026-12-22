package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Somebody without an account who wants to join one session.
 */
@Entity
@Table(name = "meeting_guest_requests")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingGuestRequestEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  // Whoever knows it is the guest: never send it to anybody else
  @Column(name = "guest_key", nullable = false, unique = true, length = 64)
  private String guestKey;

  @Column(name = "display_name", nullable = false, length = 100)
  private String displayName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private MeetingAdmissionStatusEnum status;

  @Column(name = "resolved_at")
  private LocalDateTime resolvedAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "resolved_by")
  private UserEntity resolvedBy;
}
