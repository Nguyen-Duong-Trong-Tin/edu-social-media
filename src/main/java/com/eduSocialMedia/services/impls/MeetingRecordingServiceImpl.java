package com.eduSocialMedia.services.impls;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.events.MeetingRecordingChangedEvent;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRecordingService;
import com.eduSocialMedia.services.StorageService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitEgress.EgressInfo;
import livekit.LivekitEgress.EgressStatus;
import livekit.LivekitEgress.FileInfo;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MeetingRecordingServiceImpl implements MeetingRecordingService {
  private static final Duration PLAYBACK_TTL = Duration.ofHours(1);
  private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");
  // A younger recording may still be being saved, or its reports may still be on their way
  private static final int MIN_AGE_MINUTES = 2;

  private final MeetingRecordingRepository meetingRecordingRepository;
  private final LiveKitService liveKitService;
  private final StorageService storageService;
  private final MeetingTimeUtil meetingTimeUtil;
  private final ApplicationEventPublisher eventPublisher;
  // Used instead of @Transactional because refreshUnfinished calls applyEgress on this same object
  private final TransactionTemplate transaction;

  MeetingRecordingServiceImpl(MeetingRecordingRepository meetingRecordingRepository, LiveKitService liveKitService,
      StorageService storageService, MeetingTimeUtil meetingTimeUtil, ApplicationEventPublisher eventPublisher,
      PlatformTransactionManager transactionManager) {
    this.meetingRecordingRepository = meetingRecordingRepository;
    this.liveKitService = liveKitService;
    this.storageService = storageService;
    this.meetingTimeUtil = meetingTimeUtil;
    this.eventPublisher = eventPublisher;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  @Override
  public void applyEgress(EgressInfo info) {
    this.transaction.executeWithoutResult(status -> {
      MeetingRecordingEntity recording = this.meetingRecordingRepository.lockByEgressId(info.getEgressId())
          .orElse(null);
      if (recording == null) {
        log.info("No recording for LiveKit egress {} ({})", info.getEgressId(), info.getStatus());
      } else if (info.getEgressId().equals(recording.getEgressId())) {
        applyVideo(recording, info);
      } else if (hasEnded(info) && fileOf(info).isEmpty()) {
        log.warn("Recording {} has no sound file: {}", recording.getId(), errorOf(info));
        recording.setAudioStorageKey(null);
      }
    });
  }

  @Override
  public void refreshUnfinished() {
    LocalDateTime newest = this.meetingTimeUtil.now().minusMinutes(MIN_AGE_MINUTES);
    for (MeetingRecordingEntity recording : this.meetingRecordingRepository.findAllUnfinished()) {
      if (recording.getCreatedAt().isAfter(newest)) {
        continue;
      }
      applyEgress(this.liveKitService.getEgress(recording.getEgressId())
          .orElseGet(() -> EgressInfo.newBuilder().setEgressId(recording.getEgressId())
              .setStatus(EgressStatus.EGRESS_FAILED).setError("LiveKit no longer knows this recording").build()));
    }
  }

  @Override
  public void stopAll(Long sessionId) {
    this.meetingRecordingRepository.findAllUnfinished().stream()
        .filter(recording -> recording.getSession().getId().equals(sessionId))
        .flatMap(recording -> Stream.of(recording.getEgressId(), recording.getAudioEgressId()))
        .filter(egressId -> egressId != null)
        .forEach(egressId -> {
          try {
            this.liveKitService.stopEgress(egressId);
          } catch (LiveKitException ex) {
            // It stops by itself when the room closes
            log.warn("Could not stop egress {}: {}", egressId, ex.getMessage());
          }
        });
  }

  @Override
  public PlaybackUrlResponseDto createPlaybackUrl(MeetingRecordingEntity recording, boolean download) {
    LocalDateTime recordedAt = recording.getStartedAt() == null ? recording.getCreatedAt() : recording.getStartedAt();
    String fileName = "ghi-hinh-" + recording.getMeeting().getCode() + "-" + FILE_TIME.format(recordedAt) + ".mp4";
    return this.storageService.presignGet(recording.getStorageKey(), PLAYBACK_TTL, download ? fileName : null);
  }

  @Override
  public void delete(MeetingRecordingEntity recording) {
    this.storageService.delete(recording.getStorageKey());
    if (recording.getAudioStorageKey() != null) {
      this.storageService.delete(recording.getAudioStorageKey());
    }
    this.meetingRecordingRepository.markDeleted(recording.getId());
  }

  private void applyVideo(MeetingRecordingEntity recording, EgressInfo info) {
    if (recording.getStatus() == MeetingRecordingStatusEnum.READY
        || recording.getStatus() == MeetingRecordingStatusEnum.FAILED) {
      return;
    }
    MeetingRecordingStatusEnum oldStatus = recording.getStatus();
    if (recording.getStartedAt() == null && info.getStartedAt() > 0
        && info.getStatus() != EgressStatus.EGRESS_STARTING) {
      recording.setStartedAt(this.meetingTimeUtil.fromEpoch(info.getStartedAt()));
    }

    if (hasEnded(info)) {
      recording.setEndedAt(info.getEndedAt() > 0 ? this.meetingTimeUtil.fromEpoch(info.getEndedAt())
          : this.meetingTimeUtil.now());
      FileInfo file = fileOf(info).orElse(null);
      if (file == null) {
        recording.setStatus(MeetingRecordingStatusEnum.FAILED);
        recording.setError(errorOf(info));
        log.warn("Recording {} failed: {}", recording.getId(), recording.getError());
      } else {
        recording.setStatus(MeetingRecordingStatusEnum.READY);
        recording.setSizeBytes(file.getSize());
        recording.setDurationSeconds((int) TimeUnit.NANOSECONDS.toSeconds(file.getDuration()));
      }
    } else if (info.getStatus() == EgressStatus.EGRESS_ACTIVE) {
      recording.setStatus(MeetingRecordingStatusEnum.RECORDING);
    }

    if (recording.getStatus() != oldStatus) {
      this.eventPublisher.publishEvent(new MeetingRecordingChangedEvent(recording.getId()));
    }
  }

  private static boolean hasEnded(EgressInfo info) {
    return switch (info.getStatus()) {
      case EGRESS_COMPLETE, EGRESS_FAILED, EGRESS_ABORTED, EGRESS_LIMIT_REACHED -> true;
      default -> false;
    };
  }

  /**
   * The uploaded file, empty when the recording failed. LiveKit also names the file of a failed recording.
   */
  private static Optional<FileInfo> fileOf(EgressInfo info) {
    boolean succeeded = info.getStatus() == EgressStatus.EGRESS_COMPLETE
        || info.getStatus() == EgressStatus.EGRESS_LIMIT_REACHED;
    return succeeded ? info.getFileResultsList().stream().filter(file -> file.getSize() > 0).findFirst()
        : Optional.empty();
  }

  private static String errorOf(EgressInfo info) {
    return info.getError().isBlank() ? info.getStatus().name() : info.getError();
  }
}
