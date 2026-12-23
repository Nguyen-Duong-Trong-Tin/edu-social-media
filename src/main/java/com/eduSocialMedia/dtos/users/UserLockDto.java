package com.eduSocialMedia.dtos.users;

import jakarta.validation.constraints.NotBlank;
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
public class UserLockDto {
  @NotBlank(message = "Reason is not blank")
  @Size(max = 500, message = "Reason maximum length is 500 characters")
  private String reason;

  // 1, 7 or 30. Null: until an admin unlocks the user
  private Integer days;
}
