package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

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
public class MeetingAttendanceResponseDto {
  private Long userId;
  private String fullName;
  private String email;
  private String avatar;
  private LocalDateTime firstJoinedAt;
  private LocalDateTime lastLeftAt;
  private Long totalSeconds;
  private Integer joinCount;
}
