package com.eduSocialMedia.repositories.entities;

import java.time.Duration;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "meeting_attendances")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingAttendanceEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "meeting_id", nullable = false)
  private MeetingEntity meeting;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id", nullable = false)
  private UserEntity user;

  @Column(name = "participant_sid", nullable = false, unique = true, length = 64)
  private String participantSid;

  @Column(name = "joined_at", nullable = false)
  private LocalDateTime joinedAt;

  @Column(name = "left_at")
  private LocalDateTime leftAt;

  @Column(name = "duration_seconds")
  private Integer durationSeconds;

  /**
   * Records when the user left. The two times can come from different clocks, so a time before joinedAt counts
   * as joinedAt: the duration is never negative.
   */
  public void close(LocalDateTime at) {
    this.leftAt = at.isBefore(this.joinedAt) ? this.joinedAt : at;
    this.durationSeconds = (int) Duration.between(this.joinedAt, this.leftAt).toSeconds();
  }
}
