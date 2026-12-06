package com.eduSocialMedia.controllers.admin;

import java.util.List;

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
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminGroupMemberService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/groups/{groupId}/members")
public class AdminGroupMemberController {
  private final AdminGroupMemberService groupMemberService;

  AdminGroupMemberController(AdminGroupMemberService groupMemberService) {
    this.groupMemberService = groupMemberService;
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(@PathVariable Long groupId) {
    return this.groupMemberService.find(groupId);
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(@PathVariable Long groupId,
      @Valid @RequestBody GroupMemberCreateDto createDto) {
    return this.groupMemberService.create(groupId, createDto);
  }

  @PatchMapping("/{userId}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> update(@PathVariable Long groupId,
      @PathVariable Long userId, @Valid @RequestBody GroupMemberUpdateDto updateDto) {
    return this.groupMemberService.update(groupId, userId, updateDto);
  }

  @DeleteMapping("/{userId}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long groupId, @PathVariable Long userId) {
    return this.groupMemberService.delete(groupId, userId);
  }
}
