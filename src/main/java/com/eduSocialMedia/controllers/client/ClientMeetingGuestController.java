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
import com.eduSocialMedia.annotations.PublicApi;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.GuestAdmissionResponseDto;
import com.eduSocialMedia.dtos.meetings.GuestRequestCreateDto;
import com.eduSocialMedia.dtos.meetings.GuestRequestResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingMuteDto;
import com.eduSocialMedia.dtos.meetings.MeetingPublicInfoDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingGuestService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * The guest key takes the place of an account in the public endpoints.
 */
@RestController
@RequestMapping("/v1/meetings/{code}")
public class ClientMeetingGuestController {
  private final ClientMeetingGuestService guestService;

  ClientMeetingGuestController(ClientMeetingGuestService guestService) {
    this.guestService = guestService;
  }

  @GetMapping("/public-info")
  @PublicApi
  public ResponseEntity<ResponseDto<MeetingPublicInfoDto>> findPublicInfo(@PathVariable String code) {
    return this.guestService.findPublicInfo(code);
  }

  @PostMapping("/guest-requests")
  @PublicApi
  public ResponseEntity<ResponseDto<GuestAdmissionResponseDto>> create(@PathVariable String code,
      @Valid @RequestBody GuestRequestCreateDto createDto, HttpServletRequest request) {
    return this.guestService.create(code, createDto.getDisplayName(), request.getRemoteAddr());
  }

  @GetMapping("/guest-requests/{guestKey}")
  @PublicApi
  public ResponseEntity<ResponseDto<GuestAdmissionResponseDto>> findMine(@PathVariable String code,
      @PathVariable String guestKey) {
    return this.guestService.findMine(code, guestKey);
  }

  @DeleteMapping("/guest-requests/{guestKey}")
  @PublicApi
  public ResponseEntity<ResponseDto<Object>> cancelMine(@PathVariable String code, @PathVariable String guestKey) {
    return this.guestService.cancelMine(code, guestKey);
  }

  @GetMapping("/guest-requests")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<GuestRequestResponseDto>>> findPending(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.guestService.findPending(code, me);
  }

  @PostMapping("/guest-requests/{id}/approve")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<GuestRequestResponseDto>> approve(@PathVariable String code,
      @PathVariable Long id, @CurrentUser UserEntity me) {
    return this.guestService.approve(code, id, me);
  }

  @PostMapping("/guest-requests/{id}/deny")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<GuestRequestResponseDto>> deny(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.guestService.deny(code, id, me);
  }

  // The body is optional
  @PostMapping("/guest-requests/{id}/mute")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> mute(@PathVariable String code, @PathVariable Long id,
      @RequestBody(required = false) MeetingMuteDto muteDto, @CurrentUser UserEntity me) {
    return this.guestService.mute(code, id, muteDto == null ? null : muteDto.getSource(), me);
  }

  @PostMapping("/guest-requests/{id}/remove")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> remove(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.guestService.remove(code, id, me);
  }
}
