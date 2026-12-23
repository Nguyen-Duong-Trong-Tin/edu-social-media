package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.dtos.users.UserProfileResponseDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.dtos.users.UserUploadDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminUserService;
import com.eduSocialMedia.services.client.ClientUserService;
import com.eduSocialMedia.utils.SecurityUtil;

import jakarta.validation.Valid;

/**
 * Admins write through the admin services here too: those fill the audit log and the trash.
 */
@RestController
@RequestMapping("/v1/users")
public class ClientUserController {
  private final ClientUserService userService;
  private final AdminUserService adminUserService;
  private final SecurityUtil securityUtil;

  ClientUserController(ClientUserService userService, AdminUserService adminUserService, SecurityUtil securityUtil) {
    this.userService = userService;
    this.adminUserService = adminUserService;
    this.securityUtil = securityUtil;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.CREATE_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> create(@Valid @RequestBody UserCreateDto userCreateDto) {
    return this.adminUserService.create(userCreateDto);
  }

  @PostMapping("/upload")
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.EDIT_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> upload(@Valid @ModelAttribute UserUploadDto userUploadDto, @RequestParam MultipartFile file) {
    return isAdmin() ? this.adminUserService.upload(userUploadDto, file)
        : this.userService.upload(userUploadDto, file);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.EDIT_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody UserUpdateDto userUpdateDto) {
    return isAdmin() ? this.adminUserService.update(id, userUpdateDto) : this.userService.update(id, userUpdateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_USERS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.adminUserService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<ResponseSpecification<UserResponseDto>>> find(UserFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.userService.find(query, pageable);
  }

  @PostMapping("/me/change-password")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> changePassword(@Valid @RequestBody ChangePasswordDto changePasswordDto,
      @CurrentUser UserEntity me) {
    return this.userService.changePassword(changePasswordDto, me);
  }

  // Finds people to invite: q (2+ characters) matches part of the name or the whole email; limit 10 by default, 20 max
  @GetMapping("/search")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<UserBriefResponseDto>>> search(@RequestParam(required = false) String q,
      @RequestParam(required = false) Integer limit, @CurrentUser UserEntity me) {
    return this.userService.search(q, limit, me);
  }

  @GetMapping("/profile/{slug}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<UserProfileResponseDto>> findProfile(@PathVariable String slug,
      @CurrentUser UserEntity me) {
    return this.userService.findProfile(slug, me);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> findById(@PathVariable Long id) {
    return this.userService.findById(id);
  }

  private boolean isAdmin() {
    return this.securityUtil.getPrincipal().role() == AuthTypeEnum.ACCOUNT;
  }
}
