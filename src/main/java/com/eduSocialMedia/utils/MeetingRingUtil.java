package com.eduSocialMedia.utils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Who is being called into which meeting (kept per app instance, cleared on restart). A call rings for 45 seconds.
 */
@Component
public class MeetingRingUtil {
  private static final Duration RING_TIME = Duration.ofSeconds(45);

  private final Map<Key, Ring> rings = new ConcurrentHashMap<>();

  private record Key(Long meetingId, Long calleeId) {
  }

  public record Ring(Long callerId, String meetingCode, LocalDateTime expiresAt) {
  }

  /**
   * False when the callee is already being called into this meeting.
   */
  public boolean start(Long meetingId, String meetingCode, Long calleeId, Long callerId, LocalDateTime now) {
    this.rings.values().removeIf(ring -> !ring.expiresAt().isAfter(now));
    return this.rings.putIfAbsent(new Key(meetingId, calleeId),
        new Ring(callerId, meetingCode, now.plus(RING_TIME))) == null;
  }

  /**
   * Stops the calls made by this caller and returns who was being called.
   *
   * @param calleeIdsOrNull null means everyone they are calling
   */
  public List<Long> cancel(Long meetingId, Long callerId, Collection<Long> calleeIdsOrNull, LocalDateTime now) {
    List<Long> canceled = new ArrayList<>();
    this.rings.forEach((key, ring) -> {
      if (key.meetingId().equals(meetingId) && ring.callerId().equals(callerId)
          && (calleeIdsOrNull == null || calleeIdsOrNull.contains(key.calleeId()))
          && this.rings.remove(key, ring) && ring.expiresAt().isAfter(now)) {
        canceled.add(key.calleeId());
      }
    });
    return canceled;
  }

  /**
   * Ends the call because the callee answered or declined. Empty when nobody was calling them.
   */
  public Optional<Ring> stop(Long meetingId, Long calleeId, LocalDateTime now) {
    return Optional.ofNullable(this.rings.remove(new Key(meetingId, calleeId)))
        .filter(ring -> ring.expiresAt().isAfter(now));
  }
}
