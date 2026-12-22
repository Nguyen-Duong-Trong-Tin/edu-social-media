package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

@Entity
@Table(name = "meeting_breakout_rooms")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingBreakoutRoomEntity extends BaseEntity {
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "session_id", nullable = false)
  private MeetingSessionEntity session;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "livekit_room", nullable = false, unique = true, length = 100)
  private String livekitRoom;

  // Null when the room stays open until a host closes it
  @Column(name = "ends_at")
  private LocalDateTime endsAt;

  // Set once people are told to go back: the LiveKit room is deleted at this time
  @Column(name = "closes_at")
  private LocalDateTime closesAt;

  @Column(name = "closed_at")
  private LocalDateTime closedAt;

  @OneToMany(mappedBy = "breakoutRoom", cascade = CascadeType.PERSIST)
  @OrderBy("id")
  @Builder.Default
  private List<MeetingBreakoutAssignmentEntity> assignments = new ArrayList<>();

  public boolean isAssigned(Long userId) {
    return this.assignments.stream().anyMatch(assignment -> assignment.getUser().getId().equals(userId));
  }
}
