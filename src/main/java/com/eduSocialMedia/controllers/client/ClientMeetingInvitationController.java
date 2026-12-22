package com.eduSocialMedia.controllers.client;

import java.util.List;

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
import com.eduSocialMedia.dtos.meetings.MeetingInviteDto;
import com.eduSocialMedia.dtos.meetings.MeetingInviteeResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingInvitationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}")
public class ClientMeetingInvitationController {
  private final ClientMeetingInvitationService invitationService;

  ClientMeetingInvitationController(ClientMeetingInvitationService invitationService) {
    this.invitationService = invitationService;
  }

  @PostMapping("/invitations")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingInviteeResponseDto>>> invite(@PathVariable String code,
      @Valid @RequestBody MeetingInviteDto inviteDto, @CurrentUser UserEntity me) {
    return this.invitationService.invite(code, inviteDto, me);
  }

  @GetMapping("/invitees")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingInviteeResponseDto>>> findInvitees(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.invitationService.findInvitees(code, me);
  }

  @DeleteMapping("/invitees/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> removeInvitee(@PathVariable String code, @PathVariable Long userId,
      @CurrentUser UserEntity me) {
    return this.invitationService.removeInvitee(code, userId, me);
  }
}
