package com.eduSocialMedia.dtos.meetings;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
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
public class MeetingInstantCallDto {
  @NotEmpty(message = "User ids are required")
  @Size(max = 50, message = "At most 50 users at a time")
  private List<@NotNull(message = "User id is required") Long> userIds;

  @Size(max = 255, message = "Title maximum length is 255 characters")
  private String title;
}
