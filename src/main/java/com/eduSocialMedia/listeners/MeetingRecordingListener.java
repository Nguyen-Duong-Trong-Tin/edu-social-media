package com.eduSocialMedia.listeners;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.events.MeetingRecordingChangedEvent;
import com.eduSocialMedia.events.MeetingSessionEndedEvent;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.TransactionUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class MeetingRecordingListener {
  private final MeetingRecordingRepository meetingRecordingRepository;
  private final MeetingRecordingService meetingRecordingService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final RealtimeService realtimeService;

  MeetingRecordingListener(MeetingRecordingRepository meetingRecordingRepository,
      MeetingRecordingService meetingRecordingService, MeetingRoomStateService meetingRoomStateService,
      MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil, RealtimeService realtimeService) {
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.meetingRecordingService = meetingRecordingService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.realtimeService = realtimeService;
  }

  /**
   * The room is told every time, also when the recording really starts: that repairs an update that failed before.
   */
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
  public void onRecordingChanged(MeetingRecordingChangedEvent event) {
    MeetingRecordingEntity recording = this.meetingRecordingRepository.findById(event.recordingId()).orElseThrow();
    MeetingEntity meeting = recording.getMeeting();
    if (recording.getStatus() == MeetingRecordingStatusEnum.READY) {
      this.realtimeService.sendToUsers(this.meetingAccessUtil.findHostUserIds(meeting),
          RealtimeEventDto.of(RealtimeEventType.RECORDING_READY, meeting.getCode(),
              new MeetingEventData.RecordingReady(recording.getId(), recording.getSession().getId(),
                  meeting.getTitle(), recording.getDurationSeconds()),
              this.meetingTimeUtil.now()));
    }
    TransactionUtil.runAfterCommit(() -> {
      try {
        this.meetingRoomStateService.pushRoomMetadata(meeting);
      } catch (LiveKitException ex) {
        log.warn("Could not tell the room about recording {}: {}", event.recordingId(), ex.getMessage());
      }
    });
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onSessionEnded(MeetingSessionEndedEvent event) {
    this.meetingRecordingService.stopAll(event.sessionId());
  }
}
