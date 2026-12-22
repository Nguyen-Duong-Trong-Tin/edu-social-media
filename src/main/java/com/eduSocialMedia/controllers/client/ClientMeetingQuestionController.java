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
import com.eduSocialMedia.dtos.meetings.MeetingMessageCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingQuestionFlagDto;
import com.eduSocialMedia.dtos.meetings.MeetingQuestionResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingQuestionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}/questions")
public class ClientMeetingQuestionController {
  private final ClientMeetingQuestionService questionService;

  ClientMeetingQuestionController(ClientMeetingQuestionService questionService) {
    this.questionService = questionService;
  }

  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingQuestionResponseDto>>> find(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.questionService.find(code, me);
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> create(@PathVariable String code,
      @Valid @RequestBody MeetingMessageCreateDto createDto, @CurrentUser UserEntity me) {
    return this.questionService.create(code, createDto.getContent(), me);
  }

  @PostMapping("/{id}/upvote")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> toggleUpvote(@PathVariable String code,
      @PathVariable Long id, @CurrentUser UserEntity me) {
    return this.questionService.toggleUpvote(code, id, me);
  }

  // The body can be left out
  @PostMapping("/{id}/answered")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> setAnswered(@PathVariable String code,
      @PathVariable Long id, @RequestBody(required = false) MeetingQuestionFlagDto flag, @CurrentUser UserEntity me) {
    return this.questionService.setAnswered(code, id, isOn(flag), me);
  }

  @PostMapping("/{id}/hide")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> setHidden(@PathVariable String code,
      @PathVariable Long id, @RequestBody(required = false) MeetingQuestionFlagDto flag, @CurrentUser UserEntity me) {
    return this.questionService.setHidden(code, id, isOn(flag), me);
  }

  @DeleteMapping("/{id}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.questionService.delete(code, id, me);
  }

  private static boolean isOn(MeetingQuestionFlagDto flag) {
    return flag == null || !Boolean.FALSE.equals(flag.getValue());
  }
}
