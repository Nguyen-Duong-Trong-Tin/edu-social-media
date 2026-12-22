package com.eduSocialMedia.events;

public record MeetingSessionStartedEvent(Long sessionId, Long meetingId, Long startedByUserId) {
}
