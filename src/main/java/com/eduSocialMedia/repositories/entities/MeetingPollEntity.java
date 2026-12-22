package com.eduSocialMedia.repositories.entities;

import java.util.ArrayList;
import java.util.List;

import com.eduSocialMedia.enums.MeetingPollStatusEnum;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * The votes (meeting_poll_votes) have no entity: MeetingPollRepository only adds and counts them.
 */
@Entity
@Table(name = "meeting_polls")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingPollEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "created_by", nullable = false)
  private UserEntity createdBy;

  @Column(nullable = false, length = 300)
  private String question;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  @Builder.Default
  private MeetingPollStatusEnum status = MeetingPollStatusEnum.OPEN;

  // When false, only hosts see the numbers of votes while the poll is open
  @Column(name = "show_results", nullable = false)
  @Builder.Default
  private Boolean showResults = true;

  @OneToMany(mappedBy = "poll", cascade = CascadeType.PERSIST)
  @OrderBy("sortOrder")
  @Builder.Default
  private List<MeetingPollOptionEntity> options = new ArrayList<>();
}
