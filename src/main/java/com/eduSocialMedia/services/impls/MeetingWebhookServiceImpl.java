package com.eduSocialMedia.services.impls;

import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.events.MeetingGuestJoinedEvent;
import com.eduSocialMedia.events.MeetingParticipantJoinedEvent;
import com.eduSocialMedia.repositories.MeetingAttendanceRepository;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.MeetingWebhookService;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;
import livekit.LivekitWebhook.WebhookEvent;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MeetingWebhookServiceImpl implements MeetingWebhookService {
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingAttendanceRepository meetingAttendanceRepository;
  private final MeetingBreakoutRoomRepository breakoutRoomRepository;
  private final UserRepository userRepository;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final MeetingRecordingService meetingRecordingService;
  private final MeetingTimeUtil meetingTimeUtil;
  private final ApplicationEventPublisher eventPublisher;

  MeetingWebhookServiceImpl(MeetingSessionRepository meetingSessionRepository,
      MeetingAttendanceRepository meetingAttendanceRepository, MeetingBreakoutRoomRepository breakoutRoomRepository,
      UserRepository userRepository,
      MeetingSessionLifecycleService meetingSessionLifecycleService,
      MeetingRecordingService meetingRecordingService, MeetingTimeUtil meetingTimeUtil,
      ApplicationEventPublisher eventPublisher) {
    this.meetingSessionRepository = meetingSessionRepository;
    this.meetingAttendanceRepository = meetingAttendanceRepository;
    this.breakoutRoomRepository = breakoutRoomRepository;
    this.userRepository = userRepository;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.meetingRecordingService = meetingRecordingService;
    this.meetingTimeUtil = meetingTimeUtil;
    this.eventPublisher = eventPublisher;
  }

  @Override
  @Transactional
  public void handle(WebhookEvent event) {
    switch (event.getEvent()) {
      case "participant_joined" -> onParticipantJoined(event);
      case "participant_left" -> onParticipantLeft(event);
      case "room_finished" -> onRoomFinished(event);
      case "egress_started", "egress_updated", "egress_ended" ->
        this.meetingRecordingService.applyEgress(event.getEgressInfo());
      case "room_started" -> log.info("LiveKit room {} started", event.getRoom().getName());
      default -> {
      }
    }
  }

  private void onParticipantJoined(WebhookEvent event) {
    Long guestRequestId = LiveKitIdentityUtil.guestRequestIdOf(event.getParticipant().getIdentity());
    if (guestRequestId != null) {
      this.eventPublisher.publishEvent(new MeetingGuestJoinedEvent(event.getRoom().getName(), guestRequestId));
      return;
    }
    if (this.meetingAttendanceRepository.findByParticipantSid(event.getParticipant().getSid()).isPresent()) {
      return;
    }
    MeetingAttendanceEntity attendance = createAttendance(event);
    if (attendance != null) {
      this.eventPublisher.publishEvent(new MeetingParticipantJoinedEvent(attendance.getSession().getId(),
          attendance.getMeeting().getId(), attendance.getUser().getId()));
    }
  }

  private void onParticipantLeft(WebhookEvent event) {
    // When the "joined" event was lost or is still being retried, "left" carries enough to record both
    MeetingAttendanceEntity attendance = this.meetingAttendanceRepository
        .findByParticipantSid(event.getParticipant().getSid())
        .orElseGet(() -> createAttendance(event));
    if (attendance != null && attendance.getLeftAt() == null) {
      attendance.close(this.meetingTimeUtil.fromEpoch(event.getCreatedAt()));
    }
  }

  private void onRoomFinished(WebhookEvent event) {
    this.meetingSessionRepository.findByLivekitRoom(event.getRoom().getName())
        // Everybody is in a breakout room: the main room is created again when they come back
        .filter(session -> !this.breakoutRoomRepository.existsBySessionIdAndClosedAtIsNull(session.getId()))
        .ifPresent(session -> this.meetingSessionLifecycleService.endSession(session,
            this.meetingTimeUtil.fromEpoch(event.getCreatedAt())));
  }

  /**
   * Null for rooms that are not the main room of a session, such as breakout rooms: time spent there does not count.
   * Also null for participants that are not users (guests, the egress recorder).
   */
  private MeetingAttendanceEntity createAttendance(WebhookEvent event) {
    ParticipantInfo participant = event.getParticipant();
    Long userId = LiveKitIdentityUtil.userIdOf(participant.getIdentity());
    MeetingSessionEntity session = this.meetingSessionRepository.findByLivekitRoom(event.getRoom().getName())
        .orElse(null);
    if (userId == null || session == null) {
      return null;
    }

    LocalDateTime joinedAt = this.meetingTimeUtil.fromEpoch(
        participant.getJoinedAt() > 0 ? participant.getJoinedAt() : event.getCreatedAt());
    return this.meetingAttendanceRepository.save(MeetingAttendanceEntity.builder()
        .session(session)
        .meeting(session.getMeeting())
        .user(this.userRepository.getReferenceById(userId))
        .participantSid(participant.getSid())
        .joinedAt(joinedAt)
        .build());
  }
}
