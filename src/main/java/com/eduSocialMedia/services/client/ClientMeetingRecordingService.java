package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingRecordingService {
  ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> start(String code, UserEntity me);

  ResponseEntity<ResponseDto<MeetingRecordingResponseDto>> stop(String code, UserEntity me);

  ResponseEntity<ResponseDto<List<MeetingRecordingResponseDto>>> find(String code, Long sessionId, UserEntity me);

  ResponseEntity<ResponseDto<PlaybackUrlResponseDto>> getPlaybackUrl(Long id, boolean download, UserEntity me);

  ResponseEntity<ResponseDto<Object>> delete(Long id, UserEntity me);
}
