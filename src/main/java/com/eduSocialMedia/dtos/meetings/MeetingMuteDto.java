package com.eduSocialMedia.dtos.meetings;

import com.eduSocialMedia.enums.MeetingTrackSourceEnum;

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
public class MeetingMuteDto {
  // Null means MICROPHONE
  private MeetingTrackSourceEnum source;
}
