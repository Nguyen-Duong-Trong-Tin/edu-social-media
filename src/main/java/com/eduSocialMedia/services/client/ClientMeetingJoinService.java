package com.eduSocialMedia.services.client;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingJoinService {
  /**
   * Starts a session when none is running and returns a token to enter its LiveKit room.
   */
  ResponseEntity<ResponseDto<MeetingJoinResponseDto>> join(String code, UserEntity me);

  ResponseEntity<ResponseDto<Object>> end(String code, UserEntity me);
}
