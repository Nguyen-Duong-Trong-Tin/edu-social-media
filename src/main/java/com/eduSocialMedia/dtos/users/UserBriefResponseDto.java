package com.eduSocialMedia.dtos.users;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Public view of a user, e.g. in search results. Never add the email here.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class UserBriefResponseDto {
  private Long id;
  private String fullName;
  private String slug;
  private String avatar;
}
