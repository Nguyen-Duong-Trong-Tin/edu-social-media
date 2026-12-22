package com.eduSocialMedia.controllers.client;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingNotesResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingNotesService;

@RestController
@RequestMapping("/v1/meetings/{code}")
public class ClientMeetingNotesController {
  private final ClientMeetingNotesService notesService;

  ClientMeetingNotesController(ClientMeetingNotesService notesService) {
    this.notesService = notesService;
  }

  @PostMapping("/notes/enable")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> enable(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.notesService.enable(code, me);
  }

  @GetMapping("/sessions/{sessionId}/notes")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingNotesResponseDto>> findOne(@PathVariable String code,
      @PathVariable Long sessionId, @CurrentUser UserEntity me) {
    return this.notesService.findOne(code, sessionId, me);
  }

  @PostMapping("/sessions/{sessionId}/notes")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingNotesResponseDto>> generate(@PathVariable String code,
      @PathVariable Long sessionId, @CurrentUser UserEntity me) {
    return this.notesService.generate(code, sessionId, me);
  }
}
