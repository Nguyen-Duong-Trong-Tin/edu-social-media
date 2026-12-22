package com.eduSocialMedia.dtos.groups;

import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * A group seen by the caller: both fields are null when the caller is not a member.
 */
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class MyGroupResponseDto extends GroupResponseDto {
  private GroupMemberRoleEnum myRole;
  private GroupMemberStatusEnum myStatus;
}
