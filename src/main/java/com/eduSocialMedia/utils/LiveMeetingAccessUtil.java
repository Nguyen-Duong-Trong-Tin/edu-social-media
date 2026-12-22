package com.eduSocialMedia.utils;

import java.util.List;
import java.util.function.Function;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * For what people do inside a running meeting.
 */
@Component
public class LiveMeetingAccessUtil {
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAccessUtil meetingAccessUtil;

  public LiveMeetingAccessUtil(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingAccessUtil meetingAccessUtil) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAccessUtil = meetingAccessUtil;
  }

  /**
   * Runs the action with the running session, or answers why the user may not do it.
   */
  public <T> ResponseEntity<ResponseDto<T>> asParticipant(String code, UserEntity me,
      Function<Access, ResponseEntity<ResponseDto<T>>> action) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = this.meetingSessionRepository
        .findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    if (this.meetingAccessUtil.resolveJoinMode(meeting, me.getId(), session) != MeetingJoinModeEnum.DIRECT) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_IN_MEETING));
    }
    return action.apply(new Access(meeting, session, this.meetingAccessUtil.hasHostRights(meeting, me.getId())));
  }

  public <T> ResponseEntity<ResponseDto<T>> asHost(String code, UserEntity me,
      Function<Access, ResponseEntity<ResponseDto<T>>> action) {
    return asParticipant(code, me, access -> access.isHost() ? action.apply(access)
        : ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST)));
  }

  public record Access(MeetingEntity meeting, MeetingSessionEntity session, boolean isHost) {
  }
}
