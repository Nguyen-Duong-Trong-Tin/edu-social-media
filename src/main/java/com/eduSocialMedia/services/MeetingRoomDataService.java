package com.eduSocialMedia.services;

/**
 * Pushes data messages from the server to everyone in a LiveKit room.
 */
public interface MeetingRoomDataService {
  /**
   * Sends {"type": type, "data": data} on the topic, with data written like in the HTTP responses. Best effort: a
   * failure is only logged, since the change it tells about is already saved. Do not call it in a transaction.
   */
  void broadcast(String roomName, String topic, String type, Object data);
}
