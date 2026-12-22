package com.eduSocialMedia.dtos.meetings;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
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
public class BreakoutShuffleDto {
  @NotNull(message = "Room count is required")
  @Min(value = 1, message = "There must be at least 1 room")
  @Max(value = 20, message = "There can be at most 20 rooms")
  private Integer roomCount;
}
