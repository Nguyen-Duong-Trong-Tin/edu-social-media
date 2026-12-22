package com.eduSocialMedia.services;

import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;

import livekit.LivekitEgress.EgressInfo;

/**
 * What happens to a recording once it has started, whoever asks for it. Nobody's rights are checked here.
 */
public interface MeetingRecordingService {
  /**
   * Saves what LiveKit reports on the video or the sound file of a recording. Repeats change nothing.
   */
  void applyEgress(EgressInfo info);

  /**
   * Asks LiveKit about every recording that has not finished, in case a report was lost.
   */
  void refreshUnfinished();

  /**
   * Stops what is still being recorded in the session. It only logs when LiveKit fails.
   */
  void stopAll(Long sessionId);

  /**
   * A link to the video, valid for one hour. The recording must be READY.
   */
  PlaybackUrlResponseDto createPlaybackUrl(MeetingRecordingEntity recording, boolean download);

  /**
   * Deletes the files, then marks the recording as deleted.
   */
  void delete(MeetingRecordingEntity recording);
}
