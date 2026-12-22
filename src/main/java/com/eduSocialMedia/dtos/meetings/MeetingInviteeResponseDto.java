package com.eduSocialMedia.dtos.meetings;

import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;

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
public class MeetingInviteeResponseDto {
  private Long userId;
  private String fullName;
  private String avatar;
  private String email;
  private MeetingParticipantRoleEnum role;
}
