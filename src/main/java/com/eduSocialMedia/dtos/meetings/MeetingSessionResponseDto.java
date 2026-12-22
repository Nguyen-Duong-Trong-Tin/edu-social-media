package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingSessionResponseDto {
  private Long id;
  private Long meetingId;
  private String meetingCode;
  private String meetingTitle;
  private LocalDateTime startedAt;
  private LocalDateTime endedAt;
  private Long durationSeconds;
  private Long startedById;
  private String startedByName;
  private Integer participantCount;
  private Integer recordingCount;
  private Integer pollCount;
  private Boolean hasTranscript;
  // Also while they are being made, or when that failed
  private Boolean hasNotes;
}
