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
import com.eduSocialMedia.dtos.meetings.MeetingPollCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollVoteDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingPollService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}")
public class ClientMeetingPollController {
  private final ClientMeetingPollService pollService;

  ClientMeetingPollController(ClientMeetingPollService pollService) {
    this.pollService = pollService;
  }

  @GetMapping("/polls")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingPollResponseDto>>> find(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.pollService.find(code, me);
  }

  @PostMapping("/polls")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingPollResponseDto>> create(@PathVariable String code,
      @Valid @RequestBody MeetingPollCreateDto createDto, @CurrentUser UserEntity me) {
    return this.pollService.create(code, createDto, me);
  }

  @PostMapping("/polls/{id}/vote")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingPollResponseDto>> vote(@PathVariable String code, @PathVariable Long id,
      @Valid @RequestBody MeetingPollVoteDto voteDto, @CurrentUser UserEntity me) {
    return this.pollService.vote(code, id, voteDto.getOptionId(), me);
  }

  @PostMapping("/polls/{id}/close")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingPollResponseDto>> close(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.pollService.close(code, id, me);
  }

  @DeleteMapping("/polls/{id}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.pollService.delete(code, id, me);
  }

  @GetMapping("/sessions/{sessionId}/polls/export")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<?> export(@PathVariable String code, @PathVariable Long sessionId,
      @CurrentUser UserEntity me) {
    return this.pollService.export(code, sessionId, me);
  }
}
