package com.eduSocialMedia.dtos.meetings;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * What a guest is told about their own request. Everything after the status is null until they are admitted.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class GuestAdmissionResponseDto {
  private String guestKey;
  private MeetingAdmissionStatusEnum status;

  private String serverUrl;
  private String token;
  private String identity;
  private String roomName;
  private Long sessionId;
  private Boolean allowMicrophone;
  private Boolean allowCamera;
  private Boolean muteOnEntry;
}
