package com.eduSocialMedia.utils;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.exceptions.ForbiddenException;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;

/**
 * The admin account that sent the request. Only for endpoints whose @Auth accepts nobody but ACCOUNT.
 */
@Component
public class CurrentAccountUtil {
  private final SecurityUtil securityUtil;
  private final AccountRepository accountRepository;
  private final PermissionUtil permissionUtil;

  public CurrentAccountUtil(SecurityUtil securityUtil, AccountRepository accountRepository,
      PermissionUtil permissionUtil) {
    this.securityUtil = securityUtil;
    this.accountRepository = accountRepository;
    this.permissionUtil = permissionUtil;
  }

  public AccountEntity get() {
    return this.accountRepository.findByUserName(this.securityUtil.getPrincipal().subject()).orElseThrow();
  }

  /** For endpoints whose required permission depends on the request. */
  public boolean has(String permissionCode) {
    return this.permissionUtil.getAccountPermissionCodes(this.securityUtil.getPrincipal().subject())
        .contains(permissionCode);
  }

  public void require(String permissionCode) {
    if (!has(permissionCode)) {
      throw new ForbiddenException();
    }
  }
}
