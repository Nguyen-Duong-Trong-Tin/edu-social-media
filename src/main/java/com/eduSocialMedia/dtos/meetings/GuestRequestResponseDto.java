package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A guest as the hosts see them.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class GuestRequestResponseDto {
  private Long id;
  private String displayName;
  private MeetingAdmissionStatusEnum status;
  private LocalDateTime requestedAt;
}
