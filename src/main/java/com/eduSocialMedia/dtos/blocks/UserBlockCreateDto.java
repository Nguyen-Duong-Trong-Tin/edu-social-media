package com.eduSocialMedia.dtos.blocks;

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
public class UserBlockCreateDto {
  @NotNull(message = "User id is required")
  private Long userId;
}
