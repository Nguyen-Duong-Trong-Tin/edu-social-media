package com.eduSocialMedia.services.client.impls;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingInstantCallDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.client.ClientMeetingCallService;
import com.eduSocialMedia.services.client.ClientMeetingService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingRingUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class ClientMeetingCallServiceImpl implements ClientMeetingCallService {
  private static final int MAX_TITLE_LENGTH = 255;

  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingParticipantRepository meetingParticipantRepository;
  private final UserRepository userRepository;
  private final ClientMeetingService meetingService;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingRingUtil meetingRingUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final RealtimeService realtimeService;

  ClientMeetingCallServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingParticipantRepository meetingParticipantRepository,
      UserRepository userRepository, ClientMeetingService meetingService, MeetingAccessUtil meetingAccessUtil,
      MeetingRingUtil meetingRingUtil, MeetingTimeUtil meetingTimeUtil, RealtimeService realtimeService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.userRepository = userRepository;
    this.meetingService = meetingService;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingRingUtil = meetingRingUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.realtimeService = realtimeService;
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingResponseDto>> createInstantCall(MeetingInstantCallDto callDto, UserEntity me) {
    String title = callDto.getTitle();
    if (title == null || title.isBlank()) {
      title = "Cuộc gọi của " + me.getFullName();
      title = title.substring(0, Math.min(title.length(), MAX_TITLE_LENGTH));
    }
    return this.meetingService.create(MeetingCreateDto.builder()
        .title(title)
        .accessType(MeetingAccessTypeEnum.TRUSTED)
        .hostMustJoinFirst(false)
        .inviteeIds(callDto.getUserIds())
        .build(), me);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> ring(String code, List<Long> userIds, UserEntity me) {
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

    LocalDateTime now = this.meetingTimeUtil.now();
    RealtimeEventDto ringEvent = event(RealtimeEventType.RING, code,
        new MeetingEventData.Ring(me.getId(), me.getFullName(), me.getAvatar(), meeting.getTitle()));
    for (UserEntity user : this.userRepository.findAllById(userIds)) {
      if (user.getId().equals(me.getId()) || !Boolean.TRUE.equals(user.getIsActive())
          || Boolean.TRUE.equals(user.getIsDeleted())) {
        continue;
      }
      this.meetingParticipantRepository.insertInviteeIfAbsent(meeting.getId(), user.getId(), now);
      if (this.meetingRingUtil.start(meeting.getId(), code, user.getId(), me.getId(), now)) {
        this.realtimeService.sendToUser(user.getId(), ringEvent);
      }
    }
    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<Object>> cancelRing(String code, List<Long> userIdsOrNull, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    this.realtimeService.sendToUsers(
        this.meetingRingUtil.cancel(meeting.getId(), me.getId(), userIdsOrNull, this.meetingTimeUtil.now()),
        event(RealtimeEventType.RING_CANCELED, code, Map.of()));
    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<Object>> declineRing(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    this.meetingRingUtil.stop(meeting.getId(), me.getId(), this.meetingTimeUtil.now())
        .ifPresent(ring -> {
          this.realtimeService.sendToUser(ring.callerId(), event(RealtimeEventType.RING_DECLINED, code,
              new MeetingEventData.RingDeclined(me.getId(), me.getFullName())));
          // Stops the ringing on their other tabs and devices
          this.realtimeService.sendToUser(me.getId(), event(RealtimeEventType.RING_CANCELED, code, Map.of()));
        });
    return ResponseDto.success(null);
  }

  private RealtimeEventDto event(String type, String code, Object data) {
    return RealtimeEventDto.of(type, code, data, this.meetingTimeUtil.now());
  }
}
