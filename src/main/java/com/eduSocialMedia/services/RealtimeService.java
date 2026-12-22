package com.eduSocialMedia.services;

import java.util.Collection;

import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;

/**
 * Pushes events to connected browsers. Inside a transaction they leave once it commits. Best effort: users who are
 * not connected miss them, and a failure never reaches the caller.
 */
public interface RealtimeService {
  void sendToUser(Long userId, RealtimeEventDto event);

  void sendToUsers(Collection<Long> userIds, RealtimeEventDto event);
}
