package com.eduSocialMedia.controllers.client;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingInstantCallDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingRingCancelDto;
import com.eduSocialMedia.dtos.meetings.MeetingRingDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingCallService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings")
public class ClientMeetingCallController {
  private final ClientMeetingCallService callService;

  ClientMeetingCallController(ClientMeetingCallService callService) {
    this.callService = callService;
  }

  @PostMapping("/instant-call")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingResponseDto>> createInstantCall(
      @Valid @RequestBody MeetingInstantCallDto callDto, @CurrentUser UserEntity me) {
    return this.callService.createInstantCall(callDto, me);
  }

  @PostMapping("/{code}/ring")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> ring(@PathVariable String code, @Valid @RequestBody MeetingRingDto ringDto,
      @CurrentUser UserEntity me) {
    return this.callService.ring(code, ringDto.getUserIds(), me);
  }

  // The body is optional
  @PostMapping("/{code}/ring/cancel")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> cancelRing(@PathVariable String code,
      @RequestBody(required = false) MeetingRingCancelDto cancelDto, @CurrentUser UserEntity me) {
    return this.callService.cancelRing(code, cancelDto == null ? null : cancelDto.getUserIds(), me);
  }

  @PostMapping("/{code}/ring/decline")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> declineRing(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.callService.declineRing(code, me);
  }
}
