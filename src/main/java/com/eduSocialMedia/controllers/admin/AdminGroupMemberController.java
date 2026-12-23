package com.eduSocialMedia.controllers.admin;

import java.util.List;

import org.springframework.data.domain.Pageable;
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
import com.eduSocialMedia.dtos.groupMembers.AdminGroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberFindDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminGroupMemberService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/groups/{groupId}")
public class AdminGroupMemberController {
  private final AdminGroupMemberService groupMemberService;

  AdminGroupMemberController(AdminGroupMemberService groupMemberService) {
    this.groupMemberService = groupMemberService;
  }

  // Every member at once: see findPage for the ones of big groups
  @GetMapping("/members")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(@PathVariable Long groupId) {
    return this.groupMemberService.find(groupId);
  }

  @PostMapping("/members")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(@PathVariable Long groupId,
      @Valid @RequestBody GroupMemberCreateDto createDto) {
    return this.groupMemberService.create(groupId, createDto);
  }

  @PatchMapping("/members/{userId}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> update(@PathVariable Long groupId,
      @PathVariable Long userId, @Valid @RequestBody GroupMemberUpdateDto updateDto) {
    return this.groupMemberService.update(groupId, userId, updateDto);
  }

  @DeleteMapping("/members/{userId}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long groupId, @PathVariable Long userId) {
    return this.groupMemberService.delete(groupId, userId);
  }

  @GetMapping("/member-page")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AdminGroupMemberResponseDto>>> findPage(
      @PathVariable Long groupId, GroupMemberFindDto query, Pageable pageable) {
    return this.groupMemberService.findPage(groupId, query, pageable);
  }

  @PostMapping("/members/{userId}/approve")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> approve(@PathVariable Long groupId,
      @PathVariable Long userId) {
    return this.groupMemberService.approve(groupId, userId);
  }
}
