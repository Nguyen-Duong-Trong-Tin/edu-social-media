package com.eduSocialMedia.services.client;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingNotesResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingNotesService {
  /**
   * Has notes made when the running session ends. Turns the transcript on as well.
   */
  ResponseEntity<ResponseDto<Object>> enable(String code, UserEntity me);

  /**
   * The data is null when nobody asked for notes of that session.
   */
  ResponseEntity<ResponseDto<MeetingNotesResponseDto>> findOne(String code, Long sessionId, UserEntity me);

  /**
   * Makes the notes of an ended session, again if it already has some.
   */
  ResponseEntity<ResponseDto<MeetingNotesResponseDto>> generate(String code, Long sessionId, UserEntity me);
}
