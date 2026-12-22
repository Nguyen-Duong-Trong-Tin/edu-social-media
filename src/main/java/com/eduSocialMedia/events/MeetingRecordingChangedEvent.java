package com.eduSocialMedia.events;

/**
 * LiveKit reported that a recording really started, is ready or failed.
 */
public record MeetingRecordingChangedEvent(Long recordingId) {
}
