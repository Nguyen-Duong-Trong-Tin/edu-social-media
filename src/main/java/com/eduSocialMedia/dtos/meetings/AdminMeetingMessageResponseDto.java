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
public class AdminMeetingMessageResponseDto {
  private Long id;
  private Long sessionId;
  private Long userId;
  private String fullName;
  private String avatar;
  private String content;
  private Boolean deleted;
  private LocalDateTime createdAt;
}
