package com.eduSocialMedia.controllers.client;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingHandDto;
import com.eduSocialMedia.dtos.meetings.MeetingMuteDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingHostService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}")
public class ClientMeetingHostController {
  private final ClientMeetingHostService meetingHostService;

  ClientMeetingHostController(ClientMeetingHostService meetingHostService) {
    this.meetingHostService = meetingHostService;
  }

  // The body is optional
  @PostMapping("/participants/{userId}/mute")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> mute(@PathVariable String code, @PathVariable Long userId,
      @RequestBody(required = false) MeetingMuteDto muteDto, @CurrentUser UserEntity me) {
    return this.meetingHostService.mute(code, userId, muteDto == null ? null : muteDto.getSource(), me);
  }

  @PostMapping("/mute-all")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> muteAll(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.meetingHostService.muteAll(code, me);
  }

  @PostMapping("/participants/{userId}/remove")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> remove(@PathVariable String code, @PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.meetingHostService.remove(code, userId, me);
  }

  @PutMapping("/co-hosts/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> addCoHost(@PathVariable String code, @PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.meetingHostService.addCoHost(code, userId, me);
  }

  @DeleteMapping("/co-hosts/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> removeCoHost(@PathVariable String code, @PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.meetingHostService.removeCoHost(code, userId, me);
  }

  @PostMapping("/hand")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> setHand(@PathVariable String code,
      @Valid @RequestBody MeetingHandDto handDto, @CurrentUser UserEntity me) {
    return this.meetingHostService.setHand(code, handDto.getRaised(), me);
  }

  @PostMapping("/participants/{userId}/lower-hand")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> lowerHand(@PathVariable String code, @PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.meetingHostService.lowerHand(code, userId, me);
  }

  @PostMapping("/lower-all-hands")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> lowerAllHands(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.meetingHostService.lowerAllHands(code, me);
  }
}
