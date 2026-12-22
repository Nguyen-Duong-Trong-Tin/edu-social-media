package com.eduSocialMedia.services.client.impls;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingNotesResponseDto;
import com.eduSocialMedia.enums.MeetingNotesStatusEnum;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingNotesEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.GeminiService;
import com.eduSocialMedia.services.MeetingNotesService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.client.ClientMeetingNotesService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingArchiveAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

/**
 * Not transactional: the repositories commit each change before LiveKit tells the room about it.
 */
@Service
public class ClientMeetingNotesServiceImpl implements ClientMeetingNotesService {
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingNotesRepository meetingNotesRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingArchiveAccessUtil meetingArchiveAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final MeetingNotesService meetingNotesService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final GeminiService geminiService;

  ClientMeetingNotesServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingNotesRepository meetingNotesRepository,
      MeetingAccessUtil meetingAccessUtil, MeetingArchiveAccessUtil meetingArchiveAccessUtil,
      MeetingTimeUtil meetingTimeUtil, MeetingNotesService meetingNotesService,
      MeetingRoomStateService meetingRoomStateService, GeminiService geminiService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingNotesRepository = meetingNotesRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingArchiveAccessUtil = meetingArchiveAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.meetingNotesService = meetingNotesService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.geminiService = geminiService;
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> enable(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = this.meetingSessionRepository
        .findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    if (!this.geminiService.isConfigured()) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.AI_NOT_CONFIGURED));
    }

    findOrCreate(session, me);
    this.meetingSessionRepository.startTranscript(session.getId(), this.meetingTimeUtil.now());
    this.meetingRoomStateService.pushRoomMetadata(meeting);
    return ResponseDto.success(null);
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingNotesResponseDto>> findOne(String code, Long sessionId, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingArchiveAccessUtil.isHostOrAttendee(meeting, sessionId, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.ACCESS_DENIED));
    }
    if (this.meetingSessionRepository.findByIdAndMeetingId(sessionId, meeting.getId()).isEmpty()) {
      return ResponseDto.notFound("Session not found");
    }
    return ResponseDto.success(this.meetingNotesRepository.findBySessionId(sessionId)
        .map(ClientMeetingNotesServiceImpl::toDto).orElse(null));
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingNotesResponseDto>> generate(String code, Long sessionId, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = this.meetingSessionRepository.findByIdAndMeetingId(sessionId, meeting.getId())
        .orElse(null);
    if (session == null) {
      return ResponseDto.notFound("Session not found");
    }
    if (session.getEndedAt() == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.SESSION_NOT_ENDED));
    }
    if (!this.geminiService.isConfigured()) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.AI_NOT_CONFIGURED));
    }

    // Notes that are already on their way are left alone
    this.meetingNotesRepository.restart(findOrCreate(session, me).getId());
    MeetingNotesEntity notes = this.meetingNotesRepository.findBySessionId(sessionId).orElseThrow();
    if (notes.getStatus() == MeetingNotesStatusEnum.PENDING) {
      this.meetingNotesService.schedule(session);
    }
    return ResponseDto.success(toDto(notes));
  }

  private MeetingNotesEntity findOrCreate(MeetingSessionEntity session, UserEntity me) {
    return this.meetingNotesRepository.findBySessionId(session.getId()).orElseGet(() -> {
      try {
        return this.meetingNotesRepository.saveAndFlush(MeetingNotesEntity.builder()
            .session(session)
            .status(MeetingNotesStatusEnum.PENDING)
            .requestedBy(me)
            .build());
      } catch (DataIntegrityViolationException ex) {
        // Another host asked at the same moment
        return this.meetingNotesRepository.findBySessionId(session.getId()).orElseThrow(() -> ex);
      }
    });
  }

  private static MeetingNotesResponseDto toDto(MeetingNotesEntity notes) {
    return MeetingNotesResponseDto.builder()
        .status(notes.getStatus())
        .source(notes.getSource())
        .contentMarkdown(notes.getContentMarkdown())
        .model(notes.getModel())
        .error(notes.getError())
        .updatedAt(notes.getUpdatedAt())
        .build();
  }
}
