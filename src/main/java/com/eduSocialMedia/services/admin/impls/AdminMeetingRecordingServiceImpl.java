package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.converters.MeetingRecordingConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.AdminMeetingRecordingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.admin.AdminMeetingRecordingService;

@Service
public class AdminMeetingRecordingServiceImpl implements AdminMeetingRecordingService {
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingRecordingConverter meetingRecordingConverter;
  private final MeetingRecordingService meetingRecordingService;
  private final AuditLogService auditLogService;

  AdminMeetingRecordingServiceImpl(MeetingRecordingRepository meetingRecordingRepository,
      MeetingRecordingConverter meetingRecordingConverter, MeetingRecordingService meetingRecordingService,
      AuditLogService auditLogService) {
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.meetingRecordingConverter = meetingRecordingConverter;
    this.meetingRecordingService = meetingRecordingService;
    this.auditLogService = auditLogService;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<MeetingRecordingResponseDto>>> find(
      AdminMeetingRecordingFindDto query, Pageable pageable) {
    Page<MeetingRecordingEntity> pageResult = this.meetingRecordingRepository
        .findAll(this.meetingRecordingRepository.hasCriteria(query), pageable);
    return ResponseDto.success(ResponseSpecification.of(pageResult,
        pageResult.getContent().stream().map(this.meetingRecordingConverter::toResponseDto).toList()));
  }

  @Override
  public ResponseEntity<ResponseDto<PlaybackUrlResponseDto>> getPlaybackUrl(Long id, boolean download) {
    MeetingRecordingEntity recording = this.meetingRecordingRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (recording == null) {
      return ResponseDto.notFound("Recording not found");
    }
    if (recording.getStatus() != MeetingRecordingStatusEnum.READY) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.RECORDING_NOT_READY));
    }
    return ResponseDto.success(this.meetingRecordingService.createPlaybackUrl(recording, download));
  }

  // Not transactional: it calls the storage, which must not hold a database connection
  @Override
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    MeetingRecordingEntity recording = this.meetingRecordingRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (recording == null) {
      return ResponseDto.notFound("Recording not found");
    }
    // The recorder would upload the files after they were deleted
    if (recording.getStatus() == MeetingRecordingStatusEnum.STARTING
        || recording.getStatus() == MeetingRecordingStatusEnum.RECORDING) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.RECORDING_NOT_READY));
    }
    this.meetingRecordingService.delete(recording);
    this.auditLogService.recordDone(AuditActionEnum.DELETE, AuditTargetEnum.MEETING_RECORDING, id,
        recording.getMeeting().getTitle(), null);
    return ResponseDto.success(null);
  }
}
