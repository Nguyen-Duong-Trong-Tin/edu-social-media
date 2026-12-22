package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingMessageCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingMessageResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingMessageService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}/messages")
public class ClientMeetingMessageController {
  private final ClientMeetingMessageService messageService;

  ClientMeetingMessageController(ClientMeetingMessageService messageService) {
    this.messageService = messageService;
  }

  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingMessageResponseDto>>> find(@PathVariable String code,
      @RequestParam(defaultValue = "200") int limit, @CurrentUser UserEntity me) {
    return this.messageService.find(code, limit, me);
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingMessageResponseDto>> create(@PathVariable String code,
      @Valid @RequestBody MeetingMessageCreateDto createDto, @CurrentUser UserEntity me) {
    return this.messageService.create(code, createDto.getContent(), me);
  }

  @DeleteMapping("/{id}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.messageService.delete(code, id, me);
  }
}
