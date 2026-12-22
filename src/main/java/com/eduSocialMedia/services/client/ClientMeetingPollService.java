package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingPollResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Polls of the running session. Every change is also sent to the room.
 */
public interface ClientMeetingPollService {
  /**
   * Oldest first.
   */
  ResponseEntity<ResponseDto<List<MeetingPollResponseDto>>> find(String code, UserEntity me);

  ResponseEntity<ResponseDto<MeetingPollResponseDto>> create(String code, MeetingPollCreateDto createDto,
      UserEntity me);

  /**
   * Can be called again to change the vote.
   */
  ResponseEntity<ResponseDto<MeetingPollResponseDto>> vote(String code, Long id, Long optionId, UserEntity me);

  ResponseEntity<ResponseDto<MeetingPollResponseDto>> close(String code, Long id, UserEntity me);

  ResponseEntity<ResponseDto<Object>> delete(String code, Long id, UserEntity me);

  /**
   * CSV with a row for each option of each poll, also of an ended session.
   */
  ResponseEntity<?> export(String code, Long sessionId, UserEntity me);
}
