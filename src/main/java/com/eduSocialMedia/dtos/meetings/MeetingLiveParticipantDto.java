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
public class MeetingLiveParticipantDto {
  private Long userId;
  private String fullName;
  private String avatar;
}
