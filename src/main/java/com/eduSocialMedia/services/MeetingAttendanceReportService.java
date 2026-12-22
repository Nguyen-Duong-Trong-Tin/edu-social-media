package com.eduSocialMedia.services;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingSessionResponseDto;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

/**
 * Session and attendance reports. Checks no permission: callers do.
 */
public interface MeetingAttendanceReportService {
  /**
   * The meeting and startedBy of the sessions must be loaded (or loadable).
   */
  List<MeetingSessionResponseDto> toSessionDtos(List<MeetingSessionEntity> sessions);

  /**
   * One item per user, ordered by name. A user still in the call has no lastLeftAt and is counted until now.
   */
  List<MeetingAttendanceResponseDto> buildAttendance(MeetingSessionEntity session);

  byte[] toCsv(List<MeetingAttendanceResponseDto> attendance);

  /**
   * The attendance as a CSV download.
   */
  ResponseEntity<byte[]> exportAttendance(MeetingSessionEntity session);
}
