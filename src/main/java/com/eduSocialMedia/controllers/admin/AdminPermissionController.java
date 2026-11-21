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
import com.eduSocialMedia.dtos.permissions.PermissionCreateDto;
import com.eduSocialMedia.dtos.permissions.PermissionFindDto;
import com.eduSocialMedia.dtos.permissions.PermissionResponseDto;
import com.eduSocialMedia.dtos.permissions.PermissionUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminPermissionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/permissions")
public class AdminPermissionController {
  private final AdminPermissionService permissionService;

  AdminPermissionController(AdminPermissionService permissionService) {
    this.permissionService = permissionService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.ASSIGN_PERMISSIONS)
  public ResponseEntity<ResponseDto<PermissionResponseDto>> create(@Valid @RequestBody PermissionCreateDto permissionCreateDto) {
    return this.permissionService.create(permissionCreateDto);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.ASSIGN_PERMISSIONS)
  public ResponseEntity<ResponseDto<PermissionResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody PermissionUpdateDto permissionUpdateDto) {
    return this.permissionService.update(id, permissionUpdateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.ASSIGN_PERMISSIONS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.permissionService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_PERMISSIONS)
  public ResponseEntity<ResponseDto<ResponseSpecification<PermissionResponseDto>>> find(PermissionFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.permissionService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_PERMISSIONS)
  public ResponseEntity<ResponseDto<PermissionResponseDto>> findById(@PathVariable Long id) {
    return this.permissionService.findById(id);
  }
}