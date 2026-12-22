package com.eduSocialMedia.dtos.users;

import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The page of a user, as another user sees it. Never add the email here.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class UserProfileResponseDto {
  private Long id;
  private String fullName;
  private String slug;
  private String avatar;
  private String coverPhoto;
  private String bio;
  private LocalDateTime createdAt;
  private Long friendCount;
  private Long mutualFriendCount;
  private RelationshipResponseDto relationship;
}
