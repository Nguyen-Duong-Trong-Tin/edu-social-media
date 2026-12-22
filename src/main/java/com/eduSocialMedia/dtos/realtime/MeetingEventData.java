package com.eduSocialMedia.dtos.realtime;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;

/**
 * What "data" holds for each type of meeting event.
 */
public final class MeetingEventData {
  private MeetingEventData() {
  }

  public record Started(String title, Long groupId, String groupName, String startedByName, Long sessionId) {
  }

  public record Ended(String title) {
  }

  public record JoinRequestCreated(Long userId, String fullName, String avatar, LocalDateTime requestedAt,
      boolean guest, Long guestRequestId) {
  }

  public record JoinRequestCanceled(Long userId) {
  }

  public record JoinRequestResolved(Long userId, MeetingAdmissionStatusEnum status, String resolvedByName) {
  }
}
