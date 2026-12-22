package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingSessionResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientMeetingSessionService;

@RestController
@RequestMapping("/v1")
public class ClientMeetingSessionController {
  private final ClientMeetingSessionService meetingSessionService;

  ClientMeetingSessionController(ClientMeetingSessionService meetingSessionService) {
    this.meetingSessionService = meetingSessionService;
  }

  @GetMapping("/meetings/{code}/sessions")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingSessionResponseDto>>> findByMeeting(@PathVariable String code,
      @CurrentUser UserEntity me) {
    return this.meetingSessionService.findByMeeting(code, me);
  }

  // Newest first, a "sort" parameter is ignored
  @GetMapping("/meeting-sessions")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<MeetingSessionResponseDto>>> findByGroup(
      @RequestParam Long groupId, Pageable pageable, @CurrentUser UserEntity me) {
    return this.meetingSessionService.findByGroup(groupId, pageable, me);
  }

  @GetMapping("/meetings/{code}/sessions/{sessionId}/attendance")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<MeetingAttendanceResponseDto>>> findAttendance(@PathVariable String code,
      @PathVariable Long sessionId, @CurrentUser UserEntity me) {
    return this.meetingSessionService.findAttendance(code, sessionId, me);
  }

  @GetMapping("/meetings/{code}/sessions/{sessionId}/attendance/export")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<?> exportAttendance(@PathVariable String code, @PathVariable Long sessionId,
      @CurrentUser UserEntity me) {
    return this.meetingSessionService.exportAttendance(code, sessionId, me);
  }
}
