package com.eduSocialMedia.dtos.meetings;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class BreakoutRoomsCreateDto {
  @NotNull(message = "Rooms are required")
  @Size(min = 1, max = 20, message = "There can be 1 to 20 rooms")
  private List<@Valid @NotNull(message = "A room cannot be null") Room> rooms;

  // Null: open until a host closes them
  @Min(value = 1, message = "Duration must be at least 1 minute")
  @Max(value = 180, message = "Duration must be at most 180 minutes")
  private Integer durationMinutes;

  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Getter
  @Setter
  public static class Room {
    @NotBlank(message = "Room name is required")
    @Size(max = 100, message = "Room name maximum length is 100 characters")
    private String name;

    @NotNull(message = "User ids are required")
    @Size(max = 500, message = "There are too many users")
    private List<@NotNull(message = "A user id cannot be null") Long> userIds;
  }
}
