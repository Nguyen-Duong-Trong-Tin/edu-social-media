package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinRequestResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingJoinRequestService;

@RestController
@RequestMapping("/v1/meetings/{code}/join-requests")
public class ClientMeetingJoinRequestController {
  private final ClientMeetingJoinRequestService joinRequestService;

  ClientMeetingJoinRequestController(ClientMeetingJoinRequestService joinRequestService) {
    this.joinRequestService = joinRequestService;
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> create(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.joinRequestService.create(code, me);
  }

  @GetMapping("/me")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> findMine(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.joinRequestService.findMine(code, me);
  }

  @DeleteMapping("/me")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> cancelMine(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.joinRequestService.cancelMine(code, me);
  }

  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingJoinRequestResponseDto>>> findPending(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.joinRequestService.findPending(code, me);
  }

  @PostMapping("/{userId}/approve")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> approve(@PathVariable String code,
      @PathVariable Long userId, @CurrentUser UserEntity me) {
    return this.joinRequestService.approve(code, userId, me);
  }

  @PostMapping("/{userId}/deny")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> deny(@PathVariable String code,
      @PathVariable Long userId, @CurrentUser UserEntity me) {
    return this.joinRequestService.deny(code, userId, me);
  }

  @PostMapping("/approve-all")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingJoinRequestResponseDto>>> approveAll(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.joinRequestService.approveAll(code, me);
  }
}
