package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;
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
public class BreakoutRoomResponseDto {
  // Null in a suggestion
  private Long id;
  private String name;
  private LocalDateTime endsAt;
  // People have been told to go back, nobody can enter any more
  private Boolean closing;
  private List<Member> members;

  public record Member(Long userId, String fullName, String avatar) {
  }
}
