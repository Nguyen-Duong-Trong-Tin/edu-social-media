package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingTranscriptSegmentsCreateDto.Segment;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingTranscriptService {
  /**
   * Anyone in the meeting may turn the captions on, only hosts may turn them off.
   */
  ResponseEntity<ResponseDto<Object>> setCaptions(String code, boolean enabled, UserEntity me);

  ResponseEntity<ResponseDto<Object>> start(String code, UserEntity me);

  ResponseEntity<ResponseDto<Object>> stop(String code, UserEntity me);

  /**
   * Also accepts what was said just before the transcript or the session ended.
   */
  ResponseEntity<ResponseDto<Object>> addSegments(String code, List<Segment> segments, UserEntity me);

  ResponseEntity<ResponseDto<List<MeetingTranscriptSegmentResponseDto>>> find(String code, Long sessionId,
      UserEntity me);

  /**
   * A text file, or a ResponseDto when it is refused.
   */
  ResponseEntity<?> export(String code, Long sessionId, UserEntity me);
}
