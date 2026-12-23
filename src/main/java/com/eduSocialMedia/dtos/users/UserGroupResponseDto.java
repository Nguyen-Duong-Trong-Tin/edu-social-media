package com.eduSocialMedia.dtos.users;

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
public class UserGroupResponseDto {
  private Long groupId;
  private String name;
  private String slug;
  private String avatar;
  // False when an admin hid the group
  private Boolean isActive;
  private GroupMemberRoleEnum role;
  private GroupMemberStatusEnum status;
  private LocalDateTime joinedAt;
}
