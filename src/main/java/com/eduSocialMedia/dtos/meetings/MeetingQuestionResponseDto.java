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
public class MeetingQuestionResponseDto {
  private Long id;
  private Long userId;
  private String fullName;
  private String avatar;
  private String content;
  private Boolean answered;
  private Boolean hidden;
  private Integer upvoteCount;
  // Null in what is sent to the whole room
  private Boolean upvotedByMe;
  private LocalDateTime createdAt;
  // Of two states of the same question, the one with the higher version is the latest
  private Long version;
}
