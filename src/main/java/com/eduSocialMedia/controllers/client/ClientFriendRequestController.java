package com.eduSocialMedia.controllers.client;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCountResponseDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCreateDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientFriendRequestService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/friend-requests")
public class ClientFriendRequestController {
  private final ClientFriendRequestService friendRequestService;

  ClientFriendRequestController(ClientFriendRequestService friendRequestService) {
    this.friendRequestService = friendRequestService;
  }

  @GetMapping("/received")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<FriendRequestResponseDto>>> findReceived(
      @PageableDefault(size = 20) Pageable pageable, @CurrentUser UserEntity me) {
    return this.friendRequestService.findReceived(pageable, me);
  }

  @GetMapping("/sent")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<FriendRequestResponseDto>>> findSent(
      @PageableDefault(size = 20) Pageable pageable, @CurrentUser UserEntity me) {
    return this.friendRequestService.findSent(pageable, me);
  }

  @GetMapping("/count")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<FriendRequestCountResponseDto>> count(@CurrentUser UserEntity me) {
    return this.friendRequestService.count(me);
  }

  // Accepts the request of the other user when there is one
  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<RelationshipResponseDto>> create(
      @Valid @RequestBody FriendRequestCreateDto createDto, @CurrentUser UserEntity me) {
    return this.friendRequestService.create(createDto, me);
  }

  @DeleteMapping("/{id}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> cancel(@PathVariable Long id, @CurrentUser UserEntity me) {
    return this.friendRequestService.cancel(id, me);
  }

  @PostMapping("/{id}/accept")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<RelationshipResponseDto>> accept(@PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.friendRequestService.accept(id, me);
  }

  @PostMapping("/{id}/decline")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> decline(@PathVariable Long id, @CurrentUser UserEntity me) {
    return this.friendRequestService.decline(id, me);
  }
}
