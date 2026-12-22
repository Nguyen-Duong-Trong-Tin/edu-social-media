package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingRecordingService;

@RestController
@RequestMapping("/v1")
public class ClientMeetingRecordingController {
  private final ClientMeetingRecordingService recordingService;

  ClientMeetingRecordingController(ClientMeetingRecordingService recordingService) {
    this.recordingService = recordingService;
  }

  @PostMapping("/meetings/{code}/recordings")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> start(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.recordingService.start(code, me);
  }

  @PostMapping("/meetings/{code}/recordings/stop")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> stop(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.recordingService.stop(code, me);
  }

  @GetMapping("/meetings/{code}/recordings")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingRecordingResponseDto>>> find(@PathVariable String code,
      @RequestParam(required = false) Long sessionId, @CurrentUser UserEntity me) {
    return this.recordingService.find(code, sessionId, me);
  }

  @GetMapping("/meeting-recordings/{id}/playback-url")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<PlaybackUrlResponseDto>> getPlaybackUrl(@PathVariable Long id,
      @RequestParam(defaultValue = "false") boolean download, @CurrentUser UserEntity me) {
    return this.recordingService.getPlaybackUrl(id, download, me);
  }

  @DeleteMapping("/meeting-recordings/{id}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id, @CurrentUser UserEntity me) {
    return this.recordingService.delete(id, me);
  }
}
