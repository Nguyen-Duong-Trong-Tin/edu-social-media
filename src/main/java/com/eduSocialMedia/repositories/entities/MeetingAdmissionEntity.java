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
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "meeting_admissions")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingAdmissionEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id", nullable = false)
  private UserEntity user;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private MeetingAdmissionStatusEnum status;

  @Column(name = "request_count", nullable = false)
  @Builder.Default
  private Integer requestCount = 0;

  @Column(name = "requested_at")
  private LocalDateTime requestedAt;

  // Kept while a refused user asks again: tells that request from a first one
  @Column(name = "resolved_at")
  private LocalDateTime resolvedAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "resolved_by")
  private UserEntity resolvedBy;
}
