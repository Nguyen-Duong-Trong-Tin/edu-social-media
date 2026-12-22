package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingMessageResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * The chat of the running session.
 */
public interface ClientMeetingMessageService {
  /**
   * The latest messages, oldest first. Empty when the meeting is not live.
   */
  ResponseEntity<ResponseDto<List<MeetingMessageResponseDto>>> find(String code, int limit, UserEntity me);

  ResponseEntity<ResponseDto<MeetingMessageResponseDto>> create(String code, String content, UserEntity me);

  /**
   * For the author and the hosts.
   */
  ResponseEntity<ResponseDto<Object>> delete(String code, Long id, UserEntity me);
}
