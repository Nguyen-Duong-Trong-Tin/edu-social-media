package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingQuestionResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Questions asked in the running session. Every change is also sent to the room.
 */
public interface ClientMeetingQuestionService {
  /**
   * Oldest first. Only hosts get the hidden ones.
   */
  ResponseEntity<ResponseDto<List<MeetingQuestionResponseDto>>> find(String code, UserEntity me);

  ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> create(String code, String content, UserEntity me);

  /**
   * Upvotes it, or takes the upvote back.
   */
  ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> toggleUpvote(String code, Long id, UserEntity me);

  ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> setAnswered(String code, Long id, boolean answered,
      UserEntity me);

  ResponseEntity<ResponseDto<MeetingQuestionResponseDto>> setHidden(String code, Long id, boolean hidden,
      UserEntity me);

  ResponseEntity<ResponseDto<Object>> delete(String code, Long id, UserEntity me);
}
