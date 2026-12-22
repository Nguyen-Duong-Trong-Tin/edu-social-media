package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;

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
public class MeetingJoinRequestResponseDto {
  private Long userId;
  private String fullName;
  private String avatar;
  private MeetingAdmissionStatusEnum status;
  private LocalDateTime requestedAt;
}
