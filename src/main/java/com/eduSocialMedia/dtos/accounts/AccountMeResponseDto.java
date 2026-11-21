package com.eduSocialMedia.dtos.accounts;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * The logged-in account plus its role name and permission codes, so the admin app can hide what it cannot use
 * without calling the roles API (which needs PERM_VIEW_ROLES).
 */
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AccountMeResponseDto extends AccountResponseDto {
  private String roleName;
  private List<String> permissions;
}
