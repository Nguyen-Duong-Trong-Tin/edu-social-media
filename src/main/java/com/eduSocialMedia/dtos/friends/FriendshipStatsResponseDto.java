package com.eduSocialMedia.dtos.friends;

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
public class FriendshipStatsResponseDto {
  private Long totalFriendships;
  // Today and the 6 days before
  private Long newFriendshipsLast7Days;
  private Long pendingRequests;
  private Long totalBlocks;
  // Accepted requests of the last 30 days, oldest first, days without any included
  private List<Day> daily;

  public record Day(LocalDate date, long accepted) {
  }
}
