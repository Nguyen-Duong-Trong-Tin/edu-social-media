package com.eduSocialMedia.dtos.meetings;

import java.util.List;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;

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
public class MeetingDetailResponseDto extends MeetingResponseDto {
  private MeetingRoleEnum myRole;
  private MeetingJoinModeEnum joinMode;
  private List<MeetingLiveParticipantDto> liveParticipants;
  private Integer liveParticipantCount;
  private Boolean alreadyInCall;
  private Boolean recordingActive;
  private MeetingAdmissionStatusEnum myAdmissionStatus;
}
