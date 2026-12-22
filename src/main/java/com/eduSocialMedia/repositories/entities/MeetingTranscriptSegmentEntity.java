package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Something a user said, as recognised by their own browser. Never changed afterwards.
 */
@Entity
@Table(name = "meeting_transcript_segments")
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingTranscriptSegmentEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id", nullable = false)
  private UserEntity user;

  // Plain text: whoever displays it has to escape it
  @Column(nullable = false, columnDefinition = "TEXT")
  private String text;

  @Column(length = 10)
  private String lang;

  @Column(name = "spoken_at", nullable = false)
  private LocalDateTime spokenAt;
}
