package com.eduSocialMedia.repositories.entities;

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

/**
 * The upvotes (meeting_question_upvotes) have no entity: MeetingQuestionRepository only adds and counts them.
 */
@Entity
@Table(name = "meeting_questions")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingQuestionEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id", nullable = false)
  private UserEntity user;

  // Plain text: whoever displays it has to escape it
  @Column(nullable = false, length = 1000)
  private String content;

  @Column(name = "is_answered", nullable = false)
  @Builder.Default
  private Boolean isAnswered = false;

  // Only hosts still see it
  @Column(name = "is_hidden", nullable = false)
  @Builder.Default
  private Boolean isHidden = false;
}
