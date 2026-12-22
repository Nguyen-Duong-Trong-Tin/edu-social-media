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
public class MeetingTranscriptSegmentResponseDto {
  private Long id;
  private Long userId;
  private String fullName;
  private String text;
  private String lang;
  private LocalDateTime spokenAt;
}
