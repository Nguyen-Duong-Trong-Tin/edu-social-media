package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingSessionResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingSessionService {
  ResponseEntity<ResponseDto<List<MeetingSessionResponseDto>>> findByMeeting(String code, UserEntity me);

  ResponseEntity<ResponseDto<ResponseSpecification<MeetingSessionResponseDto>>> findByGroup(Long groupId,
      Pageable pageable, UserEntity me);

  ResponseEntity<ResponseDto<List<MeetingAttendanceResponseDto>>> findAttendance(String code, Long sessionId,
      UserEntity me);

  /**
   * The CSV file, or a ResponseDto when it cannot be exported.
   */
  ResponseEntity<?> exportAttendance(String code, Long sessionId, UserEntity me);
}
