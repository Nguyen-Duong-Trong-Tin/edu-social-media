package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.permissions.PermissionFindDto;
import com.eduSocialMedia.dtos.permissions.PermissionResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminPermissionService;

@RestController
@RequestMapping("/v1/admin/permissions")
public class AdminPermissionController {
  private final AdminPermissionService permissionService;

  AdminPermissionController(AdminPermissionService permissionService) {
    this.permissionService = permissionService;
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