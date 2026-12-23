package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.blocks.BlockedUserResponseDto;
import com.eduSocialMedia.dtos.friends.AdminFriendResponseDto;
import com.eduSocialMedia.dtos.friends.FriendshipStatsResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminFriendshipService;

@RestController
@RequestMapping("/v1/admin")
public class AdminFriendshipController {
  private final AdminFriendshipService friendshipService;

  AdminFriendshipController(AdminFriendshipService friendshipService) {
    this.friendshipService = friendshipService;
  }

  @GetMapping("/users/{id}/friends")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AdminFriendResponseDto>>> findFriends(@PathVariable Long id,
      Pageable pageable) {
    return this.friendshipService.findFriends(id, pageable);
  }

  @GetMapping("/users/{id}/blocks")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<ResponseSpecification<BlockedUserResponseDto>>> findBlocks(@PathVariable Long id,
      Pageable pageable) {
    return this.friendshipService.findBlocks(id, pageable);
  }

  @GetMapping("/friendships/stats")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_USERS)
  public ResponseEntity<ResponseDto<FriendshipStatsResponseDto>> getStats() {
    return this.friendshipService.getStats();
  }
}
