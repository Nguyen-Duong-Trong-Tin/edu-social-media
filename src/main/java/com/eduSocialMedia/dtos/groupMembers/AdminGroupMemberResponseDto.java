package com.eduSocialMedia.dtos.groupMembers;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;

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
public class AdminGroupMemberResponseDto {
  private Long groupId;
  private Long userId;
  private String userFullName;
  private String userSlug;
  private String userEmail;
  private String userAvatar;
  private GroupMemberRoleEnum role;
  private GroupMemberStatusEnum status;
  private LocalDateTime joinedAt;
}
