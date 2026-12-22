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
import com.eduSocialMedia.dtos.meetings.MeetingCaptionsDto;
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentsCreateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingTranscriptService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/meetings/{code}")
public class ClientMeetingTranscriptController {
  private final ClientMeetingTranscriptService transcriptService;

  ClientMeetingTranscriptController(ClientMeetingTranscriptService transcriptService) {
    this.transcriptService = transcriptService;
  }

  @PostMapping("/captions")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> setCaptions(@PathVariable String code,
      @Valid @RequestBody MeetingCaptionsDto captionsDto, @CurrentUser UserEntity me) {
    return this.transcriptService.setCaptions(code, captionsDto.getEnabled(), me);
  }

  @PostMapping("/transcript/start")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> start(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.transcriptService.start(code, me);
  }

  @PostMapping("/transcript/stop")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> stop(@PathVariable String code, @CurrentUser UserEntity me) {
    return this.transcriptService.stop(code, me);
  }

  @PostMapping("/transcript-segments")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> addSegments(@PathVariable String code,
      @Valid @RequestBody MeetingTranscriptSegmentsCreateDto createDto, @CurrentUser UserEntity me) {
    return this.transcriptService.addSegments(code, createDto.getSegments(), me);
  }

  @GetMapping("/sessions/{sessionId}/transcript")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingTranscriptSegmentResponseDto>>> find(@PathVariable String code,
      @PathVariable Long sessionId, @CurrentUser UserEntity me) {
    return this.transcriptService.find(code, sessionId, me);
  }

  @GetMapping("/sessions/{sessionId}/transcript/export")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<?> export(@PathVariable String code, @PathVariable Long sessionId,
      @CurrentUser UserEntity me) {
    return this.transcriptService.export(code, sessionId, me);
  }
}
