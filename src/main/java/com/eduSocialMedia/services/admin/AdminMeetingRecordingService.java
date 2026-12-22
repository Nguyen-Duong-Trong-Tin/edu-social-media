package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.AdminMeetingRecordingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;

/**
 * Also covers recordings of deleted meetings: their files are still in the storage.
 */
public interface AdminMeetingRecordingService {
  ResponseEntity<ResponseDto<ResponseSpecification<MeetingRecordingResponseDto>>> find(
      AdminMeetingRecordingFindDto query, Pageable pageable);

  ResponseEntity<ResponseDto<PlaybackUrlResponseDto>> getPlaybackUrl(Long id, boolean download);

  ResponseEntity<ResponseDto<Object>> delete(Long id);
}
