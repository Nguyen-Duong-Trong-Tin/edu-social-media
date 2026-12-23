package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountFindDto;
import com.eduSocialMedia.dtos.accounts.AccountProfileUpdateDto;
import com.eduSocialMedia.dtos.accounts.AccountUpdateDto;
import com.eduSocialMedia.dtos.auth.AuthLoginDto;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.services.admin.AdminAccountService;
import com.eduSocialMedia.services.admin.AdminAuthService;

class AdminAccountSafetyTest extends AdminTestBase {
  @Autowired
  private AdminAccountService accountService;
  @Autowired
  private AdminAuthService authService;
  @Autowired
  private PasswordEncoder passwordEncoder;

  @Test
  void nobodyTouchesAnAccountWithMorePermissions() {
    AccountEntity superior = createAccount(createRole(PermissionCode.EDIT_ACCOUNTS, PermissionCode.VIEW_USERS));
    AccountEntity admin = loginAsAdmin(PermissionCode.EDIT_ACCOUNTS);

    assertError(accountService.lock(superior.getId()), 403, "HIGHER_PRIVILEGE");
    assertError(accountService.unlock(superior.getId()), 403, "HIGHER_PRIVILEGE");
    assertError(accountService.resetPassword(superior.getId()), 403, "HIGHER_PRIVILEGE");
    assertError(accountService.delete(superior.getId()), 403, "HIGHER_PRIVILEGE");
    assertThat(superior.getIsActive()).isTrue();
    assertThat(superior.getPassword()).isEqualTo("x");
    assertThat(logsOf(admin)).isEmpty();
  }

  @Test
  void nobodyLocksDeletesOrPromotesThemselves() {
    Long otherRoleId = createRole(PermissionCode.EDIT_ACCOUNTS).getId();
    AccountEntity admin = loginAsAdmin(PermissionCode.EDIT_ACCOUNTS);

    assertError(accountService.lock(admin.getId()), 403, "CANNOT_TARGET_SELF");
    assertError(accountService.delete(admin.getId()), 403, "CANNOT_TARGET_SELF");
    assertError(accountService.resetPassword(admin.getId()), 403, "CANNOT_TARGET_SELF");
    assertError(accountService.update(admin.getId(), AccountUpdateDto.builder().roleId(otherRoleId).build()), 403,
        "CANNOT_TARGET_SELF");
  }

  @Test
  void aLockedAccountCannotLogInUntilItIsUnlocked() {
    AccountEntity other = createAccount(createRole(PermissionCode.EDIT_ACCOUNTS));
    AccountEntity admin = loginAsAdmin(PermissionCode.EDIT_ACCOUNTS);
    String password = data(accountService.resetPassword(other.getId())).getTemporaryPassword();
    assertThat(login(other, password).getStatusCode().value()).isEqualTo(200);

    data(accountService.lock(other.getId()));
    assertError(login(other, password), 400, "User name or password is incorrect");
    assertError(accountService.lock(other.getId()), 409, "ALREADY_LOCKED");
    data(accountService.unlock(other.getId()));
    assertThat(login(other, password).getStatusCode().value()).isEqualTo(200);
    assertError(accountService.unlock(other.getId()), 409, "NOT_LOCKED");
    assertNotFound(accountService.lock(-1L), "Account not found");
    assertThat(logsOf(admin)).extracting(AdminAuditLogEntity::getAction).containsExactlyInAnyOrder(
        AuditActionEnum.RESET_PASSWORD, AuditActionEnum.LOCK, AuditActionEnum.UNLOCK);
  }

  @Test
  void changesTheirOwnNameAndPassword() {
    AccountEntity admin = loginAsAdmin(PermissionCode.EDIT_ACCOUNTS);
    admin.setPassword(passwordEncoder.encode("Mat-khau-cu"));
    accountRepository.saveAndFlush(admin);

    assertThat(data(authService.updateProfile(new AccountProfileUpdateDto(" Tên mới "))).getFullName())
        .isEqualTo("Tên mới");
    assertError(authService.changePassword(new ChangePasswordDto("sai", "Mat-khau-moi")), 400,
        "WRONG_CURRENT_PASSWORD");
    data(authService.changePassword(new ChangePasswordDto("Mat-khau-cu", "Mat-khau-moi")));

    assertThat(admin.getTokenVersion()).isEqualTo(1);
    assertThat(login(admin, "Mat-khau-moi").getStatusCode().value()).isEqualTo(200);
    assertThat(logsOf(admin)).extracting(AdminAuditLogEntity::getDetail).containsExactlyInAnyOrder("fullName",
        "password");
  }

  @Test
  void findsAccountsByTheirFullNameOrUserName() {
    AccountEntity other = createAccount(createRole(PermissionCode.EDIT_ACCOUNTS));
    other.setFullName("Tên " + UUID.randomUUID());
    accountRepository.saveAndFlush(other);

    for (String keyword : List.of(other.getFullName().toUpperCase(), other.getUserName().substring(3))) {
      assertThat(data(accountService.find(AccountFindDto.builder().keyword(keyword).build(), PageRequest.of(0, 10)))
          .getItems()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo(other.getId());
            assertThat(item.getRoleName()).isEqualTo(other.getRole().getName());
          });
    }
  }

  private ResponseEntity<? extends ResponseDto<?>> login(AccountEntity account, String password) {
    return authService.login(AuthLoginDto.builder().userName(account.getUserName()).password(password).build());
  }
}
