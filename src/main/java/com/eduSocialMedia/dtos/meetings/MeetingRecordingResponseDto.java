package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingRecordingResponseDto {
  private Long id;
  private Long meetingId;
  private String meetingCode;
  private String meetingTitle;
  private Long sessionId;
  private MeetingRecordingStatusEnum status;
  private Long startedById;
  private String startedByName;
  private LocalDateTime startedAt;
  private LocalDateTime endedAt;
  private Integer durationSeconds;
  private Long sizeBytes;
  private Boolean hasAudio;
  private LocalDateTime createdAt;
}
