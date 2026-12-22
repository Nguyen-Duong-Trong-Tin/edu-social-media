package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AdminMeetingResponseDto extends MeetingResponseDto {
  private Integer sessionCount;
  // When the latest session started, null when the meeting was never held
  private LocalDateTime lastSessionAt;
}
