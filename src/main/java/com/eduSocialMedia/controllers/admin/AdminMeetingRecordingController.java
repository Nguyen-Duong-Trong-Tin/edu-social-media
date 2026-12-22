package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.AdminMeetingRecordingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminMeetingRecordingService;

@RestController
@RequestMapping("/v1/admin/meeting-recordings")
public class AdminMeetingRecordingController {
  private final AdminMeetingRecordingService recordingService;

  AdminMeetingRecordingController(AdminMeetingRecordingService recordingService) {
    this.recordingService = recordingService;
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_RECORDINGS)
  public ResponseEntity<ResponseDto<ResponseSpecification<MeetingRecordingResponseDto>>> find(
      AdminMeetingRecordingFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.recordingService.find(query, pageable);
  }

  @GetMapping("/{id}/playback-url")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_RECORDINGS)
  public ResponseEntity<ResponseDto<PlaybackUrlResponseDto>> getPlaybackUrl(@PathVariable Long id,
      @RequestParam(defaultValue = "false") boolean download) {
    return this.recordingService.getPlaybackUrl(id, download);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_RECORDINGS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.recordingService.delete(id);
  }
}
