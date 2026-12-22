package com.eduSocialMedia.dtos.meetings;

import java.util.List;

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
public class MeetingRingCancelDto {
  // Null means everyone the caller is calling
  private List<Long> userIds;
}
