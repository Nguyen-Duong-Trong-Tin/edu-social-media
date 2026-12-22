package com.eduSocialMedia.listeners;

import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.events.MeetingParticipantJoinedEvent;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.MeetingRingUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

/**
 * Stops the ringing on the other tabs and devices of whoever answered.
 */
@Component
public class MeetingRingListener {
  private final MeetingRingUtil meetingRingUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final RealtimeService realtimeService;

  MeetingRingListener(MeetingRingUtil meetingRingUtil, MeetingTimeUtil meetingTimeUtil,
      RealtimeService realtimeService) {
    this.meetingRingUtil = meetingRingUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.realtimeService = realtimeService;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onParticipantJoined(MeetingParticipantJoinedEvent event) {
    this.meetingRingUtil.stop(event.meetingId(), event.userId(), this.meetingTimeUtil.now())
        .ifPresent(ring -> this.realtimeService.sendToUser(event.userId(), RealtimeEventDto.of(
            RealtimeEventType.RING_CANCELED, ring.meetingCode(), Map.of(), this.meetingTimeUtil.now())));
  }
}
