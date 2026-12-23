package com.eduSocialMedia.dtos.groupMembers;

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
public class GroupMemberFindDto {
  // Part of the name or of the email
  private String keyword;
  private GroupMemberRoleEnum role;
  private GroupMemberStatusEnum status;
}
