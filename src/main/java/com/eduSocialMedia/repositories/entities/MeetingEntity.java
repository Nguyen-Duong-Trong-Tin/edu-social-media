package com.eduSocialMedia.repositories.entities;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingAccessTypeEnum;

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
@Table(name = "meetings")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingEntity extends BaseEntity {
  @Column(nullable = false, unique = true, length = 12)
  private String code;

  @Column(nullable = false)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  // Null for personal meetings
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "group_id")
  private GroupEntity group;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "host_id", nullable = false)
  private UserEntity host;

  @Column(name = "scheduled_start_at")
  private LocalDateTime scheduledStartAt;

  @Column(name = "scheduled_end_at")
  private LocalDateTime scheduledEndAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "access_type", nullable = false, length = 20)
  @Builder.Default
  private MeetingAccessTypeEnum accessType = MeetingAccessTypeEnum.TRUSTED;

  @Column(name = "host_must_join_first", nullable = false)
  @Builder.Default
  private Boolean hostMustJoinFirst = false;

  @Column(name = "mute_on_entry", nullable = false)
  @Builder.Default
  private Boolean muteOnEntry = false;

  @Column(name = "allow_screen_share", nullable = false)
  @Builder.Default
  private Boolean allowScreenShare = true;

  @Column(name = "allow_chat", nullable = false)
  @Builder.Default
  private Boolean allowChat = true;

  @Column(name = "allow_reactions", nullable = false)
  @Builder.Default
  private Boolean allowReactions = true;

  @Column(name = "allow_microphone", nullable = false)
  @Builder.Default
  private Boolean allowMicrophone = true;

  @Column(name = "allow_camera", nullable = false)
  @Builder.Default
  private Boolean allowCamera = true;

  // People without an account may ask to join, unless the access type is RESTRICTED
  @Column(name = "allow_guests", nullable = false)
  @Builder.Default
  private Boolean allowGuests = false;

  // SEQUENCE of the calendar file: goes up with every change invitees are told about
  @Column(name = "ics_sequence", nullable = false)
  @Builder.Default
  private Integer icsSequence = 0;

  // Null until the reminder for the current start is sent
  @Column(name = "reminder_sent_at")
  private LocalDateTime reminderSentAt;

  @Column(name = "is_deleted", nullable = false)
  @Builder.Default
  private Boolean isDeleted = false;
}
