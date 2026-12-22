package com.eduSocialMedia.dtos.meetings;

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
public class MeetingQuestionFlagDto {
  // False takes it back
  @Builder.Default
  private Boolean value = true;
}
