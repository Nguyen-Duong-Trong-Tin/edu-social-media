package com.eduSocialMedia.dtos.meetings;

import java.util.List;

import jakarta.validation.constraints.Email;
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
public class MeetingInviteDto {
  // At least one of the two lists
  @Size(max = 100, message = "At most 100 users at a time")
  private List<@NotNull(message = "User id is required") Long> userIds;

  @Size(max = 50, message = "At most 50 emails at a time")
  private List<@NotBlank(message = "Email is required") @Email(message = "Email is invalid") String> emails;
}
