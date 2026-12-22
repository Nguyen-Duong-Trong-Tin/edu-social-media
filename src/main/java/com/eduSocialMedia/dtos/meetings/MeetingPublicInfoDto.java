package com.eduSocialMedia.dtos.meetings;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * What people without an account may know about a meeting.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MeetingPublicInfoDto {
  // Null when guests are not allowed
  private String title;
  private Boolean allowGuests;
  private Boolean live;
}
