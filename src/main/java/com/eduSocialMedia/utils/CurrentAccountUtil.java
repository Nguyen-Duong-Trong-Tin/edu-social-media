package com.eduSocialMedia.utils;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;

/**
 * The admin account that sent the request. Only for endpoints whose @Auth accepts nobody but ACCOUNT.
 */
@Component
public class CurrentAccountUtil {
  private final SecurityUtil securityUtil;
  private final AccountRepository accountRepository;

  public CurrentAccountUtil(SecurityUtil securityUtil, AccountRepository accountRepository) {
    this.securityUtil = securityUtil;
    this.accountRepository = accountRepository;
  }

  public AccountEntity get() {
    return this.accountRepository.findByUserName(this.securityUtil.getPrincipal().subject()).orElseThrow();
  }
}
