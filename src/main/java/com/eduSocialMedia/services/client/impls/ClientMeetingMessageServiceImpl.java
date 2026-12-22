package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Limit;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingMessageResponseDto;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingMessageRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingMessageEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingRoomDataService;
import com.eduSocialMedia.services.client.ClientMeetingMessageService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingChatLimitUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

/**
 * Not transactional: a message is committed by the repository before LiveKit tells the room about it.
 */
@Service
public class ClientMeetingMessageServiceImpl implements ClientMeetingMessageService {
  private static final String TOPIC = "chat";
  private static final int MAX_CONTENT_LENGTH = 2_000;
  private static final int MAX_LIMIT = 500;

  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingMessageRepository meetingMessageRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingChatLimitUtil meetingChatLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final MeetingRoomDataService meetingRoomDataService;

  ClientMeetingMessageServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingMessageRepository meetingMessageRepository,
      MeetingAccessUtil meetingAccessUtil, MeetingChatLimitUtil meetingChatLimitUtil,
      MeetingTimeUtil meetingTimeUtil, MeetingRoomDataService meetingRoomDataService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingMessageRepository = meetingMessageRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingChatLimitUtil = meetingChatLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.meetingRoomDataService = meetingRoomDataService;
  }

  @Override
  public ResponseEntity<ResponseDto<List<MeetingMessageResponseDto>>> find(String code, int limit, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.success(List.of());
    }
    if (!isInMeeting(meeting, session, me)) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_IN_MEETING));
    }
    return ResponseDto.success(this.meetingMessageRepository
        .findAllBySessionIdAndIsDeletedFalseOrderByCreatedAtDescIdDesc(session.getId(),
            Limit.of(Math.clamp(limit, 1, MAX_LIMIT)))
        .reversed().stream().map(this::toDto).toList());
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingMessageResponseDto>> create(String code, String content, UserEntity me) {
    // PostgreSQL refuses the null character in text
    String text = content.replace("\0", "").strip();
    if (text.isEmpty()) {
      return ResponseDto.badRequest(List.of("Content is required"));
    }
    if (text.length() > MAX_CONTENT_LENGTH) {
      return ResponseDto.badRequest(List.of("Content maximum length is 2000 characters"));
    }

    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    if (!isInMeeting(meeting, session, me)) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_IN_MEETING));
    }
    if (!Boolean.TRUE.equals(meeting.getAllowChat())
        && !this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.CHAT_DISABLED));
    }
    if (!this.meetingChatLimitUtil.tryAcquire(me.getId(), this.meetingTimeUtil.now())) {
      return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
    }

    MeetingMessageResponseDto message = toDto(this.meetingMessageRepository.save(MeetingMessageEntity.builder()
        .session(session)
        .meeting(meeting)
        .user(me)
        .content(text)
        .build()));
    this.meetingRoomDataService.broadcast(session.getLivekitRoom(), TOPIC, "MESSAGE_CREATED", message);
    return ResponseDto.created(message);
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> delete(String code, Long id, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingMessageEntity message = this.meetingMessageRepository
        .findByIdAndMeetingIdAndIsDeletedFalse(id, meeting.getId()).orElse(null);
    if (message == null) {
      return ResponseDto.notFound("Message not found");
    }
    if (!message.getUser().getId().equals(me.getId())
        && !this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }

    message.setIsDeleted(true);
    this.meetingMessageRepository.save(message);
    if (message.getSession().getEndedAt() == null) {
      this.meetingRoomDataService.broadcast(message.getSession().getLivekitRoom(), TOPIC, "MESSAGE_DELETED",
          Map.of("id", id));
    }
    return ResponseDto.success(null);
  }

  private MeetingSessionEntity findActiveSession(MeetingEntity meeting) {
    return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
  }

  private boolean isInMeeting(MeetingEntity meeting, MeetingSessionEntity session, UserEntity me) {
    return this.meetingAccessUtil.resolveJoinMode(meeting, me.getId(), session) == MeetingJoinModeEnum.DIRECT;
  }

  private MeetingMessageResponseDto toDto(MeetingMessageEntity message) {
    UserEntity user = message.getUser();
    return MeetingMessageResponseDto.builder()
        .id(message.getId())
        .sessionId(message.getSession().getId())
        .userId(user.getId())
        .fullName(user.getFullName())
        .avatar(user.getAvatar())
        .content(message.getContent())
        .createdAt(message.getCreatedAt())
        .build();
  }
}
