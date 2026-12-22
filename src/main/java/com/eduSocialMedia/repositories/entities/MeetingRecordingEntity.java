package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;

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
@Table(name = "meeting_recordings")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingRecordingEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "meeting_id", nullable = false)
  private MeetingEntity meeting;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "started_by")
  private UserEntity startedBy;

  @Column(name = "egress_id", nullable = false, unique = true, length = 64)
  private String egressId;

  // Null when the separate sound file could not be started
  @Column(name = "audio_egress_id", unique = true, length = 64)
  private String audioEgressId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private MeetingRecordingStatusEnum status;

  @Column(name = "storage_key", columnDefinition = "TEXT")
  private String storageKey;

  @Column(name = "audio_storage_key", columnDefinition = "TEXT")
  private String audioStorageKey;

  @Column(name = "size_bytes")
  private Long sizeBytes;

  @Column(name = "duration_seconds")
  private Integer durationSeconds;

  @Column(name = "started_at")
  private LocalDateTime startedAt;

  // Set as soon as a host stops the recording, while its status still waits for LiveKit to finish the file
  @Column(name = "ended_at")
  private LocalDateTime endedAt;

  @Column(columnDefinition = "TEXT")
  private String error;

  @Column(name = "is_deleted", nullable = false)
  @Builder.Default
  private Boolean isDeleted = false;
}
