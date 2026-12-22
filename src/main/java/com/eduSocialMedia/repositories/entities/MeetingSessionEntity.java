package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "meeting_sessions")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingSessionEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "meeting_id", nullable = false)
  private MeetingEntity meeting;

  @Column(name = "livekit_room", nullable = false, unique = true, length = 100)
  private String livekitRoom;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "started_by")
  private UserEntity startedBy;

  @Column(name = "started_at", nullable = false)
  private LocalDateTime startedAt;

  // Null while the session is running
  @Column(name = "ended_at")
  private LocalDateTime endedAt;

  @Column(name = "captions_active", nullable = false)
  @Builder.Default
  private Boolean captionsActive = false;

  // The latest start, null when nobody ever turned the transcript on
  @Column(name = "transcript_started_at")
  private LocalDateTime transcriptStartedAt;

  // Null while the transcript is on
  @Column(name = "transcript_stopped_at")
  private LocalDateTime transcriptStoppedAt;

  public boolean isTranscriptActive() {
    return this.transcriptStartedAt != null && this.transcriptStoppedAt == null;
  }
}
