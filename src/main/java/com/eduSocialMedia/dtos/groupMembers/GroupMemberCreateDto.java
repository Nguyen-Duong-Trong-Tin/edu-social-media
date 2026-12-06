package com.eduSocialMedia.dtos.groupMembers;

import com.eduSocialMedia.enums.GroupMemberRoleEnum;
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
public class GroupMemberCreateDto {
  @NotNull(message = "User id is required")
  private Long userId;

  @NotNull(message = "Role is required")
  private GroupMemberRoleEnum role;
}
