package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingNotesSourceEnum;
import com.eduSocialMedia.enums.MeetingNotesStatusEnum;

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
public class MeetingNotesResponseDto {
  private MeetingNotesStatusEnum status;
  private MeetingNotesSourceEnum source;
  private String contentMarkdown;
  private String model;
  private String error;
  private LocalDateTime updatedAt;
}
