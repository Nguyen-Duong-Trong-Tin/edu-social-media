package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;
import java.util.List;

import com.eduSocialMedia.enums.MeetingPollStatusEnum;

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
public class MeetingPollResponseDto {
  private Long id;
  private Long createdById;
  private String question;
  private MeetingPollStatusEnum status;
  private Boolean showResults;
  private List<Option> options;
  private Integer totalVotes;
  // Null when the user has not voted, and always in what is sent to the whole room
  private Long myOptionId;
  private LocalDateTime createdAt;
  // Of two states of the same poll, the one with the higher version is the latest
  private Long version;

  /**
   * @param count null while the results are hidden from the user
   */
  public record Option(Long id, String label, Integer count) {
  }
}
