package com.eduSocialMedia.services.impls;

import java.util.List;

import org.springframework.stereotype.Service;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomDataService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Service
public class MeetingRoomDataServiceImpl implements MeetingRoomDataService {
  private final LiveKitService liveKitService;
  // The mapper of the HTTP responses. The other ObjectMapper bean writes dates as arrays
  private final JsonMapper jsonMapper;

  MeetingRoomDataServiceImpl(LiveKitService liveKitService, JsonMapper jsonMapper) {
    this.liveKitService = liveKitService;
    this.jsonMapper = jsonMapper;
  }

  @Override
  public void broadcast(String roomName, String topic, String type, Object data) {
    try {
      this.liveKitService.sendData(roomName, topic, this.jsonMapper.writeValueAsString(new Message(type, data)),
          List.of());
    } catch (LiveKitException ex) {
      log.warn("Could not send {} to room {}: {}", type, roomName, ex.getMessage());
    }
  }

  private record Message(String type, Object data) {
  }
}
