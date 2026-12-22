package com.eduSocialMedia.services.admin;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.AdminMeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingFindDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingMessageResponseDto;
import com.eduSocialMedia.dtos.meetings.AdminMeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingStatsResponseDto;

public interface AdminMeetingService {
  ResponseEntity<ResponseDto<ResponseSpecification<AdminMeetingResponseDto>>> find(AdminMeetingFindDto query,
      Pageable pageable);

  ResponseEntity<ResponseDto<MeetingStatsResponseDto>> getStats();

  ResponseEntity<ResponseDto<AdminMeetingDetailResponseDto>> findById(Long id);

  ResponseEntity<ResponseDto<List<MeetingAttendanceResponseDto>>> findAttendance(Long id, Long sessionId);

  /**
   * A CSV file, or a ResponseDto when the session does not exist.
   */
  ResponseEntity<?> exportAttendance(Long id, Long sessionId);

  /**
   * The whole chat, with the deleted messages.
   */
  ResponseEntity<ResponseDto<List<AdminMeetingMessageResponseDto>>> findMessages(Long id, Long sessionId);

  ResponseEntity<ResponseDto<Object>> end(Long id);

  ResponseEntity<ResponseDto<Object>> delete(Long id);
}
