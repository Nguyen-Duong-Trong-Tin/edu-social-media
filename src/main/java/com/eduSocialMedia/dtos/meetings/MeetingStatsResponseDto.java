package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDate;
import java.util.List;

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
public class MeetingStatsResponseDto {
  private Long liveMeetings;
  private Long liveParticipants;
  private Long sessionsToday;
  private Long minutesThisMonth;
  private Long recordingsCount;
  private Long recordingsBytes;
  // The last 30 days, oldest first, days without sessions included
  private List<Day> daily;

  public record Day(LocalDate date, int sessions, long minutes) {
  }
}
