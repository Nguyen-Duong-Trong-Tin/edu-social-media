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

  // Either the user or the guest request is null, also below
  public record JoinRequestCanceled(Long userId, Long guestRequestId) {
  }

  public record JoinRequestResolved(Long userId, Long guestRequestId, MeetingAdmissionStatusEnum status,
      String resolvedByName) {
  }

  public record Invited(String title, LocalDateTime scheduledStartAt, String invitedByName) {
  }

  public record Reminder(String title, LocalDateTime scheduledStartAt) {
  }

  public record Ring(Long callerId, String callerName, String callerAvatar, String title) {
  }

  public record RingDeclined(Long userId, String fullName) {
  }

  public record RecordingReady(Long recordingId, Long sessionId, String title, Integer durationSeconds) {
  }

  public record NotesReady(Long sessionId, String title) {
  }

  public record BreakoutAssigned(Long breakoutId, String name, LocalDateTime endsAt) {
  }

  public record BreakoutClosed(int returnInSeconds) {
  }

  public record BreakoutHelpRequested(Long breakoutId, String breakoutName, Long userId, String fullName) {
  }
}
