package com.eduSocialMedia.dtos.meetings;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class MeetingTranscriptSegmentsCreateDto {
  @Valid
  @NotEmpty(message = "Segments are required")
  @Size(max = 20, message = "At most 20 segments can be sent at once")
  private List<@NotNull(message = "Segment is required") Segment> segments;

  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Getter
  @Setter
  public static class Segment {
    @NotBlank(message = "Text is required")
    @Size(max = 1000, message = "Text maximum length is 1000 characters")
    private String text;

    @Pattern(regexp = "[A-Za-z]{2,3}(-[A-Za-z0-9]{2,6})?", message = "Lang is invalid")
    private String lang;

    // Epoch milliseconds, by the clock of the user's device
    @NotNull(message = "SpokenAt is required")
    private Long spokenAt;
  }
}
