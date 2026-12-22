package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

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
public class AdminMeetingFindDto {
  // Part of the title or the code
  private String keyword;
  private Long groupId;
  private String hostName;
  private Boolean live;

  // Days the meeting was created, both included
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate from;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate to;
}
