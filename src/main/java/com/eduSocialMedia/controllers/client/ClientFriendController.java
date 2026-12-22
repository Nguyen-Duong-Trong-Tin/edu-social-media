package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friends.FriendResponseDto;
import com.eduSocialMedia.dtos.friends.FriendSuggestionResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientFriendService;

@RestController
@RequestMapping("/v1/friends")
public class ClientFriendController {
  private final ClientFriendService friendService;

  ClientFriendController(ClientFriendService friendService) {
    this.friendService = friendService;
  }

  // The friends of userId, mine by default
  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<FriendResponseDto>>> find(
      @RequestParam(required = false) Long userId, @RequestParam(required = false) String keyword,
      @PageableDefault(size = 20) Pageable pageable, @CurrentUser UserEntity me) {
    return this.friendService.find(userId, keyword, pageable, me);
  }

  @DeleteMapping("/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> unfriend(@PathVariable Long userId, @CurrentUser UserEntity me) {
    return this.friendService.unfriend(userId, me);
  }

  @GetMapping("/mutual/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<UserBriefResponseDto>>> findMutual(
      @PathVariable Long userId, @PageableDefault(size = 20) Pageable pageable, @CurrentUser UserEntity me) {
    return this.friendService.findMutual(userId, pageable, me);
  }

  @GetMapping("/relationship/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<RelationshipResponseDto>> getRelationship(@PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.friendService.getRelationship(userId, me);
  }

  @GetMapping("/relationships")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<RelationshipResponseDto>>> getRelationships(
      @RequestParam List<Long> userIds, @CurrentUser UserEntity me) {
    return this.friendService.getRelationships(userIds, me);
  }

  // People I may know: 20 by default, 50 at most
  @GetMapping("/suggestions")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<FriendSuggestionResponseDto>>> findSuggestions(
      @RequestParam(required = false) Integer limit, @CurrentUser UserEntity me) {
    return this.friendService.findSuggestions(limit, me);
  }

  @PostMapping("/suggestions/{userId}/dismiss")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> dismissSuggestion(@PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.friendService.dismissSuggestion(userId, me);
  }
}
