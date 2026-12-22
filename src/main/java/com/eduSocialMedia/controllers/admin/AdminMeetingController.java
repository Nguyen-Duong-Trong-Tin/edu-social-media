package com.eduSocialMedia.controllers.admin;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.AdminMeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingFindDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingMessageResponseDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingStatsResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminMeetingService;

@RestController
@RequestMapping("/v1/admin/meetings")
public class AdminMeetingController {
  private final AdminMeetingService meetingService;

  AdminMeetingController(AdminMeetingService meetingService) {
    this.meetingService = meetingService;
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_MEETINGS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AdminMeetingResponseDto>>> find(AdminMeetingFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.meetingService.find(query, pageable);
  }

  @GetMapping("/stats")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_MEETINGS)
  public ResponseEntity<ResponseDto<MeetingStatsResponseDto>> getStats() {
    return this.meetingService.getStats();
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_MEETINGS)
  public ResponseEntity<ResponseDto<AdminMeetingDetailResponseDto>> findById(@PathVariable Long id) {
    return this.meetingService.findById(id);
  }

  @GetMapping("/{id}/sessions/{sessionId}/attendance")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_MEETINGS)
  public ResponseEntity<ResponseDto<List<MeetingAttendanceResponseDto>>> findAttendance(@PathVariable Long id,
      @PathVariable Long sessionId) {
    return this.meetingService.findAttendance(id, sessionId);
  }

  @GetMapping("/{id}/sessions/{sessionId}/attendance/export")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_MEETINGS)
  public ResponseEntity<?> exportAttendance(@PathVariable Long id, @PathVariable Long sessionId) {
    return this.meetingService.exportAttendance(id, sessionId);
  }

  @GetMapping("/{id}/sessions/{sessionId}/messages")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_MEETINGS)
  public ResponseEntity<ResponseDto<List<AdminMeetingMessageResponseDto>>> findMessages(@PathVariable Long id,
      @PathVariable Long sessionId) {
    return this.meetingService.findMessages(id, sessionId);
  }

  @PostMapping("/{id}/end")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_MEETINGS)
  public ResponseEntity<ResponseDto<Object>> end(@PathVariable Long id) {
    return this.meetingService.end(id);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_MEETINGS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.meetingService.delete(id);
  }
}
