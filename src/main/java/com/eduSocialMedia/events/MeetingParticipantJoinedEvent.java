package com.eduSocialMedia.events;

public record MeetingParticipantJoinedEvent(Long sessionId, Long meetingId, Long userId) {
}
