package com.eduSocialMedia.dtos.meetings;

import jakarta.validation.constraints.NotBlank;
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
public class MeetingMessageCreateDto {
  // The maximum length counts after trimming, so the service checks it
  @NotBlank(message = "Content is required")
  private String content;
}
