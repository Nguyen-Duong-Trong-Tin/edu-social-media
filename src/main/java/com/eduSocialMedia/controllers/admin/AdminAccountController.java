package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.accounts.AccountCreateDto;
import com.eduSocialMedia.dtos.accounts.AccountFindDto;
import com.eduSocialMedia.dtos.accounts.AccountResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountUpdateDto;
import com.eduSocialMedia.dtos.auth.TemporaryPasswordResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminAccountService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/accounts")
public class AdminAccountController {
  private final AdminAccountService accountService;

  AdminAccountController(AdminAccountService accountService) {
    this.accountService = accountService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.CREATE_ACCOUNTS)
  public ResponseEntity<ResponseDto<AccountResponseDto>> create(@Valid @RequestBody AccountCreateDto accountCreateDto) {
    return this.accountService.create(accountCreateDto);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_ACCOUNTS)
  public ResponseEntity<ResponseDto<AccountResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody AccountUpdateDto accountUpdateDto) {
    return this.accountService.update(id, accountUpdateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_ACCOUNTS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.accountService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_ACCOUNTS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AccountResponseDto>>> find(AccountFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.accountService.find(query, pageable);
  }

  @PostMapping("/{id}/lock")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_ACCOUNTS)
  public ResponseEntity<ResponseDto<AccountResponseDto>> lock(@PathVariable Long id) {
    return this.accountService.lock(id);
  }

  @PostMapping("/{id}/unlock")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_ACCOUNTS)
  public ResponseEntity<ResponseDto<AccountResponseDto>> unlock(@PathVariable Long id) {
    return this.accountService.unlock(id);
  }

  @PostMapping("/{id}/reset-password")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_ACCOUNTS)
  public ResponseEntity<ResponseDto<TemporaryPasswordResponseDto>> resetPassword(@PathVariable Long id) {
    return this.accountService.resetPassword(id);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_ACCOUNTS)
  public ResponseEntity<ResponseDto<AccountResponseDto>> findById(@PathVariable Long id) {
    return this.accountService.findById(id);
  }
}
