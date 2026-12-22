package com.eduSocialMedia.services.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;

import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.events.MeetingRecordingChangedEvent;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.exceptions.StorageException;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.StorageService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitEgress.EgressInfo;
import livekit.LivekitEgress.EgressStatus;
import livekit.LivekitEgress.FileInfo;

class MeetingRecordingServiceImplTest {
  // 2026-12-20T19:00:00 in Asia/Ho_Chi_Minh, in nanoseconds like egress reports
  private static final long T0 = 1797768000_000_000_000L;
  private static final long SECOND = 1_000_000_000L;
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 19, 0);

  private final MeetingRecordingRepository recordingRepository = mock(MeetingRecordingRepository.class);
  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final StorageService storageService = mock(StorageService.class);
  private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
  private final MeetingRecordingServiceImpl service = new MeetingRecordingServiceImpl(recordingRepository,
      liveKitService, storageService, new MeetingTimeUtil("Asia/Ho_Chi_Minh"), eventPublisher,
      mock(PlatformTransactionManager.class));

  private final MeetingRecordingEntity recording = MeetingRecordingEntity.builder()
      .id(5L)
      .meeting(MeetingEntity.builder().id(12L).code("abc-defg-hij").build())
      .session(MeetingSessionEntity.builder().id(44L).build())
      .egressId("EG_V").audioEgressId("EG_A")
      .status(MeetingRecordingStatusEnum.STARTING)
      .storageKey("a.mp4").audioStorageKey("a.ogg")
      .createdAt(LocalDateTime.of(2020, 1, 1, 0, 0))
      .build();

  @BeforeEach
  void setUp() {
    when(recordingRepository.lockByEgressId("EG_V")).thenReturn(Optional.of(recording));
    when(recordingRepository.lockByEgressId("EG_A")).thenReturn(Optional.of(recording));
    when(recordingRepository.findAllUnfinished()).thenReturn(List.of(recording));
  }

  @Test
  void followsTheVideoFromStartToReadyHoweverOftenReportsAreSent() {
    for (int i = 0; i < 2; i++) {
      service.applyEgress(info("EG_V", EgressStatus.EGRESS_ACTIVE).build());
    }
    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.RECORDING);
    assertThat(recording.getStartedAt()).isEqualTo(START);

    for (int i = 0; i < 2; i++) {
      service.applyEgress(finished("EG_V", EgressStatus.EGRESS_COMPLETE));
    }
    // A late report must not reopen it
    service.applyEgress(info("EG_V", EgressStatus.EGRESS_ACTIVE).build());

    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.READY);
    assertThat(recording.getDurationSeconds()).isEqualTo(62);
    assertThat(recording.getSizeBytes()).isEqualTo(1000);
    assertThat(recording.getEndedAt()).isEqualTo(START.plusSeconds(65));
    verify(eventPublisher, times(2)).publishEvent(new MeetingRecordingChangedEvent(5L));
  }

  @Test
  void aRecordingCutAtTheLimitIsKept() {
    service.applyEgress(finished("EG_V", EgressStatus.EGRESS_LIMIT_REACHED));

    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.READY);
    assertThat(recording.getStartedAt()).isEqualTo(START);
  }

  @ParameterizedTest
  @EnumSource(value = EgressStatus.class, names = { "EGRESS_FAILED", "EGRESS_ABORTED", "EGRESS_LIMIT_REACHED" })
  void aVideoWithoutFileHasFailed(EgressStatus status) {
    service.applyEgress(info("EG_V", status).setError("boom").build());

    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.FAILED);
    assertThat(recording.getError()).isEqualTo("boom");
    assertThat(recording.getEndedAt()).isNotNull();
  }

  @Test
  void theSoundFileNeverChangesTheStatus() {
    service.applyEgress(finished("EG_A", EgressStatus.EGRESS_COMPLETE));
    assertThat(recording.getAudioStorageKey()).isEqualTo("a.ogg");

    service.applyEgress(info("EG_A", EgressStatus.EGRESS_FAILED).build());
    assertThat(recording.getAudioStorageKey()).isNull();
    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.STARTING);
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void refreshFinishesRecordingsWhoseReportWasLost() {
    when(liveKitService.getEgress("EG_V"))
        .thenReturn(Optional.of(finished("EG_V", EgressStatus.EGRESS_COMPLETE)));

    service.refreshUnfinished();

    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.READY);
  }

  @Test
  void refreshFailsRecordingsLiveKitForgotAndLeavesNewOnesAlone() {
    recording.setCreatedAt(LocalDateTime.now().plusDays(1));
    service.refreshUnfinished();
    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.STARTING);

    recording.setCreatedAt(START.minusYears(5));
    service.refreshUnfinished();
    assertThat(recording.getStatus()).isEqualTo(MeetingRecordingStatusEnum.FAILED);
  }

  @Test
  void stopAllStopsBothFilesOfThatSessionEvenWhenOneFails() {
    doThrow(new LiveKitException("down")).when(liveKitService).stopEgress("EG_V");

    service.stopAll(43L);
    verify(liveKitService, never()).stopEgress(any());

    service.stopAll(44L);
    verify(liveKitService).stopEgress("EG_V");
    verify(liveKitService).stopEgress("EG_A");
  }

  @Test
  void downloadLinksCarryAFileName() {
    recording.setStartedAt(START);

    service.createPlaybackUrl(recording, true);
    service.createPlaybackUrl(recording, false);

    verify(storageService).presignGet("a.mp4", Duration.ofHours(1), "ghi-hinh-abc-defg-hij-20261220-1900.mp4");
    verify(storageService).presignGet("a.mp4", Duration.ofHours(1), null);
  }

  @Test
  void aRecordingWhoseFilesCannotBeDeletedStaysListed() {
    doThrow(new StorageException("down", null)).when(storageService).delete("a.ogg");
    try {
      service.delete(recording);
    } catch (StorageException expected) {
      // Checked below
    }
    verify(recordingRepository, never()).markDeleted(any());
  }

  private static EgressInfo.Builder info(String egressId, EgressStatus status) {
    return EgressInfo.newBuilder().setEgressId(egressId).setStatus(status).setStartedAt(T0);
  }

  private static EgressInfo finished(String egressId, EgressStatus status) {
    return info(egressId, status).setEndedAt(T0 + 65 * SECOND)
        .addFileResults(FileInfo.newBuilder().setSize(1000).setDuration(62 * SECOND + SECOND / 2)).build();
  }
}
