package com.eduSocialMedia.controllers.admin;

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
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.BulkResultDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auth.TemporaryPasswordResponseDto;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserBulkDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.dtos.users.UserGroupResponseDto;
import com.eduSocialMedia.dtos.users.UserLockDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.dtos.users.UserSummaryDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.dtos.users.UserUploadDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminUserModerationService;
import com.eduSocialMedia.services.admin.AdminUserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/users")
public class AdminUserController {
  private final AdminUserService userService;
  private final AdminUserModerationService moderationService;

  AdminUserController(AdminUserService userService, AdminUserModerationService moderationService) {
    this.userService = userService;
    this.moderationService = moderationService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.CREATE_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> create(@Valid @RequestBody UserCreateDto userCreateDto) {
    return this.userService.create(userCreateDto);
  }

  @PostMapping("/upload")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> upload(@Valid @ModelAttribute UserUploadDto userUploadDto, @RequestParam MultipartFile file) {
    return this.userService.upload(userUploadDto, file);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_USERS)
  public ResponseEntity<ResponseDto<UserResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody UserUpdateDto userUpdateDto) {
    return this.userService.update(id, userUpdateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_USERS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.userService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AdminUserResponseDto>>> find(UserFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.userService.find(query, pageable);
  }

  @GetMapping("/export")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = { PermissionCode.EXPORT_DATA, PermissionCode.VIEW_USERS })
  public ResponseEntity<byte[]> export(UserFindDto query, Pageable pageable) {
    return this.userService.export(query, pageable);
  }

  // The permission depends on the action: the service checks it
  @PostMapping("/bulk")
  @Auth({ AuthTypeEnum.ACCOUNT })
  public ResponseEntity<ResponseDto<BulkResultDto>> bulk(@Valid @RequestBody UserBulkDto userBulkDto) {
    return this.moderationService.bulk(userBulkDto);
  }

  @PostMapping("/{id}/lock")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.LOCK_USERS)
  public ResponseEntity<ResponseDto<AdminUserResponseDto>> lock(@PathVariable Long id,
      @Valid @RequestBody UserLockDto userLockDto) {
    return this.moderationService.lock(id, userLockDto);
  }

  @PostMapping("/{id}/unlock")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.LOCK_USERS)
  public ResponseEntity<ResponseDto<AdminUserResponseDto>> unlock(@PathVariable Long id) {
    return this.moderationService.unlock(id);
  }

  @PostMapping("/{id}/force-logout")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.LOCK_USERS)
  public ResponseEntity<ResponseDto<Object>> forceLogout(@PathVariable Long id) {
    return this.moderationService.forceLogout(id);
  }

  @PostMapping("/{id}/reset-password")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_USERS)
  public ResponseEntity<ResponseDto<TemporaryPasswordResponseDto>> resetPassword(@PathVariable Long id) {
    return this.moderationService.resetPassword(id);
  }

  @GetMapping("/{id}/summary")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<UserSummaryDto>> findSummary(@PathVariable Long id) {
    return this.userService.findSummary(id);
  }

  @GetMapping("/{id}/groups")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<ResponseSpecification<UserGroupResponseDto>>> findGroups(@PathVariable Long id,
      Pageable pageable) {
    return this.userService.findGroups(id, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<AdminUserResponseDto>> findById(@PathVariable Long id) {
    return this.userService.findById(id);
  }
}
