package com.eduSocialMedia.dtos.friends;

import com.eduSocialMedia.enums.RelationshipStatusEnum;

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
public class RelationshipResponseDto {
  private Long userId;
  private RelationshipStatusEnum status;
  // Only while a request is pending
  private Long requestId;
  private Long mutualFriendCount;
  private Long friendCount;
}
