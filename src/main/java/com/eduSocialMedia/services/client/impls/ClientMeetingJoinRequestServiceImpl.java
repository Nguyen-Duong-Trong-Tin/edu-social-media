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
import com.eduSocialMedia.dtos.meetings.MeetingJoinRequestResponseDto;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.client.ClientMeetingJoinRequestService;
import com.eduSocialMedia.utils.JoinRequestLimitUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class ClientMeetingJoinRequestServiceImpl implements ClientMeetingJoinRequestService {
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAdmissionRepository meetingAdmissionRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final JoinRequestLimitUtil joinRequestLimitUtil;
  private final RealtimeService realtimeService;

  ClientMeetingJoinRequestServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingAdmissionRepository meetingAdmissionRepository,
      MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil,
      JoinRequestLimitUtil joinRequestLimitUtil, RealtimeService realtimeService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAdmissionRepository = meetingAdmissionRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.joinRequestLimitUtil = joinRequestLimitUtil;
    this.realtimeService = realtimeService;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> create(String code, UserEntity me) {
    MeetingEntity meeting = findMeeting(code);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }

    // Locked before the join mode is resolved, so that both see the same admission
    MeetingAdmissionEntity admission = this.meetingAdmissionRepository
        .lockBySessionIdAndUserId(session.getId(), me.getId()).orElse(null);
    MeetingJoinModeEnum joinMode = this.meetingAccessUtil.resolveJoinMode(meeting, me.getId(), session);
    if (joinMode == MeetingJoinModeEnum.DIRECT) {
      return ResponseDto.success(toDto(me, MeetingAdmissionStatusEnum.ADMITTED, null));
    }
    if (joinMode == MeetingJoinModeEnum.DENIED) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.ACCESS_DENIED));
    }
    if (joinMode == MeetingJoinModeEnum.WAIT_FOR_HOST) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }

    LocalDateTime now = this.meetingTimeUtil.now();
    if (!this.joinRequestLimitUtil.tryAcquire(session.getId(), me.getId(), now)) {
      return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
    }

    if (admission == null) {
      admission = MeetingAdmissionEntity.builder().session(session).user(me).build();
    }
    admission.setStatus(MeetingAdmissionStatusEnum.PENDING);
    admission.setRequestCount(admission.getRequestCount() + 1);
    admission.setRequestedAt(now);
    this.meetingAdmissionRepository.save(admission);

    this.realtimeService.sendToUsers(this.meetingAccessUtil.findHostUserIds(meeting),
        event(RealtimeEventType.JOIN_REQUEST_CREATED, meeting,
            new MeetingEventData.JoinRequestCreated(me.getId(), me.getFullName(), me.getAvatar(), now, false, null)));
    return ResponseDto.success(toDto(me, MeetingAdmissionStatusEnum.PENDING, now));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> findMine(String code, UserEntity me) {
    MeetingEntity meeting = findMeeting(code);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    return ResponseDto.success(session == null ? null
        : this.meetingAdmissionRepository.findBySessionIdAndUserId(session.getId(), me.getId())
            .map(this::toDto).orElse(null));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> cancelMine(String code, UserEntity me) {
    MeetingEntity meeting = findMeeting(code);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    MeetingAdmissionEntity admission = session == null ? null
        : this.meetingAdmissionRepository.lockBySessionIdAndUserId(session.getId(), me.getId()).orElse(null);
    if (admission == null || admission.getStatus() != MeetingAdmissionStatusEnum.PENDING) {
      return ResponseDto.success(null);
    }

    if (admission.getResolvedAt() == null) {
      this.meetingAdmissionRepository.delete(admission);
    } else {
      // Deleting would forget that a host refused or removed this user, and let them back in
      admission.setStatus(MeetingAdmissionStatusEnum.DENIED);
    }
    this.realtimeService.sendToUsers(this.meetingAccessUtil.findHostUserIds(meeting),
        event(RealtimeEventType.JOIN_REQUEST_CANCELED, meeting,
            new MeetingEventData.JoinRequestCanceled(me.getId(), null)));
    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<MeetingJoinRequestResponseDto>>> findPending(String code, UserEntity me) {
    MeetingEntity meeting = findMeeting(code);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    return ResponseDto.success(session == null ? List.of()
        : this.meetingAdmissionRepository.findAllBySessionIdAndStatusOrderByRequestedAtAscIdAsc(session.getId(),
            MeetingAdmissionStatusEnum.PENDING).stream().map(this::toDto).toList());
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> approve(String code, Long userId,
      UserEntity me) {
    return resolve(code, userId, MeetingAdmissionStatusEnum.ADMITTED, me);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> deny(String code, Long userId, UserEntity me) {
    return resolve(code, userId, MeetingAdmissionStatusEnum.DENIED, me);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<List<MeetingJoinRequestResponseDto>>> approveAll(String code, UserEntity me) {
    MeetingEntity meeting = findMeeting(code);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }

    List<MeetingAdmissionEntity> admissions = this.meetingAdmissionRepository
        .lockAllBySessionIdAndStatus(session.getId(), MeetingAdmissionStatusEnum.PENDING);
    applyDecision(meeting, admissions, MeetingAdmissionStatusEnum.ADMITTED, me);
    return ResponseDto.success(admissions.stream().map(this::toDto).toList());
  }

  private ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> resolve(String code, Long userId,
      MeetingAdmissionStatusEnum decision, UserEntity me) {
    MeetingEntity meeting = findMeeting(code);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }

    MeetingAdmissionEntity admission = this.meetingAdmissionRepository
        .lockBySessionIdAndUserId(session.getId(), userId).orElse(null);
    // Also when another host was faster or the user canceled
    if (admission == null || admission.getStatus() != MeetingAdmissionStatusEnum.PENDING) {
      return ResponseDto.notFound("Join request not found");
    }
    applyDecision(meeting, List.of(admission), decision, me);
    return ResponseDto.success(toDto(admission));
  }

  private void applyDecision(MeetingEntity meeting, List<MeetingAdmissionEntity> admissions,
      MeetingAdmissionStatusEnum decision, UserEntity me) {
    if (admissions.isEmpty()) {
      return;
    }
    LocalDateTime now = this.meetingTimeUtil.now();
    String userEventType = decision == MeetingAdmissionStatusEnum.ADMITTED ? RealtimeEventType.JOIN_REQUEST_APPROVED
        : RealtimeEventType.JOIN_REQUEST_DENIED;
    List<Long> otherHostIds = this.meetingAccessUtil.findHostUserIds(meeting).stream()
        .filter(hostId -> !hostId.equals(me.getId()))
        .toList();

    for (MeetingAdmissionEntity admission : admissions) {
      admission.setStatus(decision);
      admission.setResolvedAt(now);
      admission.setResolvedBy(me);

      Long userId = admission.getUser().getId();
      this.realtimeService.sendToUser(userId, event(userEventType, meeting, Map.of()));
      this.realtimeService.sendToUsers(otherHostIds, event(RealtimeEventType.JOIN_REQUEST_RESOLVED, meeting,
          new MeetingEventData.JoinRequestResolved(userId, null, decision, me.getFullName())));
    }
  }

  private MeetingEntity findMeeting(String code) {
    return this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
  }

  private MeetingSessionEntity findActiveSession(MeetingEntity meeting) {
    return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
  }

  private RealtimeEventDto event(String type, MeetingEntity meeting, Object data) {
    return RealtimeEventDto.of(type, meeting.getCode(), data, this.meetingTimeUtil.now());
  }

  private MeetingJoinRequestResponseDto toDto(MeetingAdmissionEntity admission) {
    return toDto(admission.getUser(), admission.getStatus(), admission.getRequestedAt());
  }

  private MeetingJoinRequestResponseDto toDto(UserEntity user, MeetingAdmissionStatusEnum status,
      LocalDateTime requestedAt) {
    return MeetingJoinRequestResponseDto.builder()
        .userId(user.getId())
        .fullName(user.getFullName())
        .avatar(user.getAvatar())
        .status(status)
        .requestedAt(requestedAt)
        .build();
  }
}
