package com.eduSocialMedia.dtos.meetings;

import java.util.List;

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
public class MeetingPollCreateDto {
  @NotBlank(message = "Question is required")
  @Size(max = 300, message = "Question maximum length is 300 characters")
  private String question;

  @NotNull(message = "Options are required")
  @Size(min = 2, max = 10, message = "A poll has 2 to 10 options")
  private List<@NotBlank(message = "An option cannot be empty") @Size(max = 200,
      message = "Option maximum length is 200 characters") String> options;

  @NotNull(message = "Show results is required")
  private Boolean showResults;
}
