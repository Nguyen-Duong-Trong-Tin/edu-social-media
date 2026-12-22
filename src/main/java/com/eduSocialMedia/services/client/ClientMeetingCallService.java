package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingInstantCallDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Calling people into a meeting: their browsers ring.
 */
public interface ClientMeetingCallService {
  /**
   * Creates the meeting only. The caller joins it, then rings.
   */
  ResponseEntity<ResponseDto<MeetingResponseDto>> createInstantCall(MeetingInstantCallDto callDto, UserEntity me);

  ResponseEntity<ResponseDto<Object>> ring(String code, List<Long> userIds, UserEntity me);

  /**
   * @param userIdsOrNull null means everyone the caller is calling
   */
  ResponseEntity<ResponseDto<Object>> cancelRing(String code, List<Long> userIdsOrNull, UserEntity me);

  ResponseEntity<ResponseDto<Object>> declineRing(String code, UserEntity me);
}
