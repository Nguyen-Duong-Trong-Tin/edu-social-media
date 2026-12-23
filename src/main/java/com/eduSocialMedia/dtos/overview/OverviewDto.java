package com.eduSocialMedia.dtos.overview;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Whatever the account may not see is null.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class OverviewDto {
  private Totals totals;
  private Todo todo;
  // Oldest first, one for every day of the period. Null for an account that may see none of it
  private List<Day> daily;

  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Getter
  @Setter
  public static class Totals {
    private Total users;
    private Total groups;
    private Total articles;
    private Total meetings;
  }

  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Getter
  @Setter
  public static class Total {
    private long total;
    // "new" is a reserved word
    @JsonProperty("new")
    private long newCount;
    // In percent, compared with as many days before. Null when there were none
    private Double change;
  }

  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Getter
  @Setter
  public static class Todo {
    // Things that were reported, not reports
    private Long openReports;
    private Long pendingMembers;
    // Users whose lock ends within 24 hours
    private Long expiringLocks;
  }

  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Getter
  @Setter
  public static class Day {
    private LocalDate date;
    private Long users;
    private Long articles;
    private Long meetings;
  }
}
