package com.eduSocialMedia.controllers.client;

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
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientGroupMemberService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/groups/{groupId}/members")
public class ClientGroupMemberController {
  private final ClientGroupMemberService groupMemberService;

  ClientGroupMemberController(ClientGroupMemberService groupMemberService) {
    this.groupMemberService = groupMemberService;
  }

  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(@PathVariable Long groupId,
      @CurrentUser UserEntity me) {
    return this.groupMemberService.find(groupId, me);
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(@PathVariable Long groupId,
      @Valid @RequestBody GroupMemberCreateDto createDto, @CurrentUser UserEntity me) {
    return this.groupMemberService.create(groupId, createDto, me);
  }

  @PatchMapping("/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<GroupMemberResponseDto>> update(@PathVariable Long groupId,
      @PathVariable Long userId, @Valid @RequestBody GroupMemberUpdateDto updateDto, @CurrentUser UserEntity me) {
    return this.groupMemberService.update(groupId, userId, updateDto, me);
  }

  @DeleteMapping("/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long groupId, @PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.groupMemberService.delete(groupId, userId, me);
  }
}
