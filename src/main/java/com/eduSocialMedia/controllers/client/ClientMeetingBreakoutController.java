package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomsCreateDto;
import com.eduSocialMedia.dtos.meetings.BreakoutShuffleDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingBreakoutService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}/breakouts")
public class ClientMeetingBreakoutController {
  private final ClientMeetingBreakoutService breakoutService;

  ClientMeetingBreakoutController(ClientMeetingBreakoutService breakoutService) {
    this.breakoutService = breakoutService;
  }

  @PostMapping("/shuffle")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> shuffle(@PathVariable String code,
      @Valid @RequestBody BreakoutShuffleDto shuffleDto, @CurrentUser UserEntity me) {
    return this.breakoutService.shuffle(code, shuffleDto.getRoomCount(), me);
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> open(@PathVariable String code,
      @Valid @RequestBody BreakoutRoomsCreateDto createDto, @CurrentUser UserEntity me) {
    return this.breakoutService.open(code, createDto, me);
  }

  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> find(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.breakoutService.find(code, me);
  }

  @PostMapping("/{id}/join")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingJoinResponseDto>> join(@PathVariable String code, @PathVariable Long id,
      @CurrentUser UserEntity me) {
    return this.breakoutService.join(code, id, me);
  }

  @PostMapping("/close")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> close(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.breakoutService.close(code, me);
  }

  @PostMapping("/help")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> askForHelp(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.breakoutService.askForHelp(code, me);
  }
}
