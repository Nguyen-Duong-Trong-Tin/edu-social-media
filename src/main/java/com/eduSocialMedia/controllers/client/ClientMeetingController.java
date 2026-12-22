package com.eduSocialMedia.controllers.client;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingJoinService;
import com.eduSocialMedia.services.client.ClientMeetingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings")
public class ClientMeetingController {
  private final ClientMeetingService meetingService;
  private final ClientMeetingJoinService meetingJoinService;

  ClientMeetingController(ClientMeetingService meetingService, ClientMeetingJoinService meetingJoinService) {
    this.meetingService = meetingService;
    this.meetingJoinService = meetingJoinService;
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingResponseDto>> create(@Valid @RequestBody MeetingCreateDto createDto,
      @CurrentUser UserEntity me) {
    return this.meetingService.create(createDto, me);
  }

  // The scope decides the order, a "sort" parameter is ignored
  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<MeetingResponseDto>>> find(MeetingFindDto query,
      Pageable pageable, @CurrentUser UserEntity me) {
    return this.meetingService.find(query, pageable, me);
  }

  @GetMapping("/{code}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingDetailResponseDto>> findByCode(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.meetingService.findByCode(code, me);
  }

  @PatchMapping("/{code}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingResponseDto>> update(@PathVariable String code,
      @Valid @RequestBody MeetingUpdateDto updateDto, @CurrentUser UserEntity me) {
    return this.meetingService.update(code, updateDto, me);
  }

  @DeleteMapping("/{code}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.meetingService.delete(code, me);
  }

  @PostMapping("/{code}/join")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingJoinResponseDto>> join(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.meetingJoinService.join(code, me);
  }

  @PostMapping("/{code}/end")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> end(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.meetingJoinService.end(code, me);
  }
}
