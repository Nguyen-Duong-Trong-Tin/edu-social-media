package com.eduSocialMedia.dtos.friends;

import java.util.List;

import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.enums.FriendSuggestionReasonEnum;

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
public class FriendSuggestionResponseDto {
  private UserBriefResponseDto user;
  private Long mutualFriendCount;
  private Long commonGroupCount;
  private FriendSuggestionReasonEnum reason;
  // At most 3
  private List<UserBriefResponseDto> mutualFriendsPreview;
}
