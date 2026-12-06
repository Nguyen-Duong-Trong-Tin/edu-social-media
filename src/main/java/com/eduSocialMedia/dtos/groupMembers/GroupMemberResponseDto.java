package com.eduSocialMedia.dtos.groupMembers;

import com.eduSocialMedia.dtos.BaseResponseDto;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class GroupMemberResponseDto extends BaseResponseDto {
  private Long groupId;
  private Long userId;
  private String userFullName;
  private GroupMemberRoleEnum role;
  private GroupMemberStatusEnum status;
}
