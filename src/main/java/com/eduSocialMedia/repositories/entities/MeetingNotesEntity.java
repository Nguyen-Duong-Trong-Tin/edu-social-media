package com.eduSocialMedia.repositories.entities;

import com.eduSocialMedia.enums.MeetingNotesSourceEnum;
import com.eduSocialMedia.enums.MeetingNotesStatusEnum;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "meeting_notes")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingNotesEntity extends BaseEntity {
  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false, unique = true)
  private MeetingSessionEntity session;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private MeetingNotesStatusEnum status;

  @Enumerated(EnumType.STRING)
  @Column(length = 20)
  private MeetingNotesSourceEnum source;

  // Stays while the notes are made again, until the new ones are ready
  @Column(name = "content_markdown", columnDefinition = "TEXT")
  private String contentMarkdown;

  @Column(length = 100)
  private String model;

  // Shown to the user
  @Column(columnDefinition = "TEXT")
  private String error;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "requested_by")
  private UserEntity requestedBy;
}
