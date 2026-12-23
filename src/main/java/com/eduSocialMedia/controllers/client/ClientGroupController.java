package com.eduSocialMedia.controllers.client;

import java.util.List;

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
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groups.GroupCreateDto;
import com.eduSocialMedia.dtos.groups.GroupFindDto;
import com.eduSocialMedia.dtos.groups.GroupResponseDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.dtos.groups.MyGroupResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminGroupService;
import com.eduSocialMedia.services.client.ClientGroupService;

import jakarta.validation.Valid;

/**
 * Admins write through the admin services here too: those fill the audit log and the trash.
 */
@RestController
@RequestMapping("/v1/groups")
public class ClientGroupController {
  private final ClientGroupService groupService;
  private final AdminGroupService adminGroupService;

  ClientGroupController(ClientGroupService groupService, AdminGroupService adminGroupService) {
    this.groupService = groupService;
    this.adminGroupService = adminGroupService;
  }

  // Users create groups and become their owner; admins create groups through /v1/admin/groups
  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<GroupResponseDto>> create(@Valid @RequestBody GroupCreateDto groupCreateDto,
      @CurrentUser UserEntity me) {
    return this.groupService.create(groupCreateDto, me);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody GroupUpdateDto groupUpdateDto) {
    return this.adminGroupService.update(id, groupUpdateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_GROUPS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.adminGroupService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupResponseDto>>> find(GroupFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.groupService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<GroupResponseDto>> findById(@PathVariable Long id) {
    return this.groupService.findById(id);
  }

  @GetMapping("/slug/{slug}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MyGroupResponseDto>> findBySlug(@PathVariable String slug,
      @CurrentUser UserEntity me) {
    return this.groupService.findBySlug(slug, me);
  }

  // Groups the caller is an approved member of, e.g. to pick one when scheduling a meeting
  @GetMapping("/my")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MyGroupResponseDto>>> findMine(@CurrentUser UserEntity me) {
    return this.groupService.findMine(me);
  }
}
