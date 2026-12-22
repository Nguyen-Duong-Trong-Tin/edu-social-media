package com.eduSocialMedia.dtos.meetings;

import com.eduSocialMedia.enums.MeetingRoleEnum;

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
public class MeetingJoinResponseDto {
  private String serverUrl;
  private String token;
  private String identity;
  private String roomName;
  private Long sessionId;
  private MeetingRoleEnum role;
}
