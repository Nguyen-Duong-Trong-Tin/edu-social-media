package com.eduSocialMedia.services.impls;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.services.LiveKitService;

import io.livekit.server.AccessToken;
import io.livekit.server.CanPublish;
import io.livekit.server.CanPublishData;
import io.livekit.server.CanPublishSources;
import io.livekit.server.CanSubscribe;
import io.livekit.server.CanUpdateOwnMetadata;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import io.livekit.server.RoomServiceClient;
import io.livekit.server.ServerError;
import livekit.LivekitModels;
import lombok.extern.slf4j.Slf4j;
import retrofit2.Call;
import retrofit2.Response;

@Slf4j
@Service
public class LiveKitServiceImpl implements LiveKitService {
  private static final long JOIN_TOKEN_TTL_MS = TimeUnit.MINUTES.toMillis(10);
  // Error code LiveKit answers with when the room or participant does not exist
  private static final String NOT_FOUND = "not_found";
  // LiveKit forwards mutePublishedTrack and sendData to the node running the room. When the room or participant
  // is gone, they answer this code after a ~3 s timeout instead of not_found
  private static final String UNAVAILABLE = "unavailable";
  // Source names allowed in join tokens, with the enum a permission update takes for each
  private static final Map<String, LivekitModels.TrackSource> TRACK_SOURCES = Map.of(
      "camera", LivekitModels.TrackSource.CAMERA,
      "microphone", LivekitModels.TrackSource.MICROPHONE,
      "screen_share", LivekitModels.TrackSource.SCREEN_SHARE,
      "screen_share_audio", LivekitModels.TrackSource.SCREEN_SHARE_AUDIO);

  private final RoomServiceClient roomServiceClient;
  private final String clientUrl;
  private final String apiKey;
  private final String apiSecret;
  private final int emptyTimeoutSeconds;
  private final int departureTimeoutSeconds;
  private final int maxParticipants;

  LiveKitServiceImpl(RoomServiceClient roomServiceClient,
      @Value("${livekit.url}") String clientUrl,
      @Value("${livekit.api_key}") String apiKey,
      @Value("${livekit.api_secret}") String apiSecret,
      @Value("${meeting.empty_timeout_seconds}") int emptyTimeoutSeconds,
      @Value("${meeting.departure_timeout_seconds}") int departureTimeoutSeconds,
      @Value("${meeting.max_participants}") int maxParticipants) {
    this.roomServiceClient = roomServiceClient;
    this.clientUrl = clientUrl;
    this.apiKey = apiKey;
    this.apiSecret = apiSecret;
    this.emptyTimeoutSeconds = emptyTimeoutSeconds;
    this.departureTimeoutSeconds = departureTimeoutSeconds;
    this.maxParticipants = maxParticipants;
  }

  /**
   * Checks once at startup that LiveKit answers. It only logs: the app keeps running when LiveKit is down.
   */
  @EventListener(ApplicationReadyEvent.class)
  public void checkConnection() {
    if (apiSecret.isBlank()) {
      log.warn("LIVEKIT_API_SECRET is empty, meetings will not work until it is set (see docker/meet/livekit.yaml)");
      return;
    }
    try {
      log.info("LiveKit OK ({} active rooms)", listRooms().size());
    } catch (Exception ex) {
      log.warn("LiveKit check failed, meetings will not work until it passes: {}", ex.getMessage());
    }
  }

  @Override
  public String createJoinToken(String roomName, String identity, String name, String metadataJson,
      List<String> publishSources) {
    List<String> sources = List.copyOf(publishSources);
    requireKnownSources(sources);

    AccessToken token = new AccessToken(apiKey, apiSecret);
    token.setTtl(JOIN_TOKEN_TTL_MS);
    token.setIdentity(identity);
    token.setName(name);
    token.setMetadata(metadataJson);
    token.addGrants(
        new RoomJoin(true),
        new RoomName(roomName),
        new CanSubscribe(true),
        new CanPublish(!sources.isEmpty()),
        new CanPublishSources(sources),
        new CanPublishData(true),
        new CanUpdateOwnMetadata(false));
    return token.toJwt();
  }

  @Override
  public void ensureRoom(String roomName, String metadataJson) {
    execute("createRoom", roomServiceClient.createRoom(roomName, emptyTimeoutSeconds, maxParticipants, null,
        metadataJson, null, null, null, departureTimeoutSeconds));
  }

  @Override
  public boolean roomExists(String roomName) {
    return !executeList("listRooms", roomServiceClient.listRooms(List.of(roomName))).isEmpty();
  }

  @Override
  public void deleteRoom(String roomName) {
    execute("deleteRoom", roomServiceClient.deleteRoom(roomName));
  }

  @Override
  public List<LivekitModels.Room> listRooms() {
    return executeList("listRooms", roomServiceClient.listRooms());
  }

  @Override
  public List<LivekitModels.ParticipantInfo> listParticipants(String roomName) {
    return executeList("listParticipants", roomServiceClient.listParticipants(roomName));
  }

  @Override
  public Optional<LivekitModels.ParticipantInfo> getParticipant(String roomName, String identity) {
    return execute("getParticipant", roomServiceClient.getParticipant(roomName, identity));
  }

  @Override
  public void removeParticipant(String roomName, String identity) {
    execute("removeParticipant", roomServiceClient.removeParticipant(roomName, identity));
  }

  @Override
  public void mutePublishedTrack(String roomName, String identity, String trackSid, boolean muted) {
    execute("mutePublishedTrack", roomServiceClient.mutePublishedTrack(roomName, identity, trackSid, muted),
        () -> getParticipant(roomName, identity).isPresent());
  }

  @Override
  public void updateParticipantMetadata(String roomName, String identity, String metadataJson) {
    execute("updateParticipant", roomServiceClient.updateParticipant(roomName, identity, null, metadataJson));
  }

  @Override
  public void updateParticipantPermission(String roomName, String identity, List<String> publishSources) {
    requireKnownSources(publishSources);
    LivekitModels.ParticipantPermission permission = LivekitModels.ParticipantPermission.newBuilder()
        .setCanSubscribe(true)
        .setCanPublish(!publishSources.isEmpty())
        .addAllCanPublishSources(publishSources.stream().map(TRACK_SOURCES::get).toList())
        .setCanPublishData(true)
        .setCanUpdateMetadata(false)
        .build();
    execute("updateParticipant", roomServiceClient.updateParticipant(roomName, identity, null, null, permission));
  }

  @Override
  public void updateRoomMetadata(String roomName, String metadataJson) {
    execute("updateRoomMetadata", roomServiceClient.updateRoomMetadata(roomName, metadataJson));
  }

  @Override
  public void sendData(String roomName, String topic, String jsonPayload, List<String> destinationIdentities) {
    List<String> destinations = destinationIdentities == null ? List.of() : destinationIdentities;
    execute("sendData", roomServiceClient.sendData(roomName, jsonPayload.getBytes(StandardCharsets.UTF_8),
        LivekitModels.DataPacket.Kind.RELIABLE, List.of(), destinations, topic), () -> roomExists(roomName));
  }

  @Override
  public String getClientUrl() {
    return clientUrl;
  }

  private <T> Optional<T> execute(String action, Call<T> call) {
    return execute(action, call, null);
  }

  /**
   * Runs the call and returns its body. Empty when LiveKit answers not_found (and for calls without a body);
   * any other failure throws LiveKitException.
   * targetExists, for calls answering "unavailable" when their target is gone, tells that case from an outage.
   */
  private <T> Optional<T> execute(String action, Call<T> call, BooleanSupplier targetExists) {
    Response<T> response;
    try {
      response = call.execute();
    } catch (IOException | RuntimeException ex) {
      // RuntimeException covers a body that cannot be parsed, e.g. api_url pointing at another server
      throw new LiveKitException("LiveKit " + action + " failed: " + ex, ex);
    }
    if (response.isSuccessful()) {
      return Optional.ofNullable(response.body());
    }

    ServerError error = ServerError.from(response);
    String code = error != null ? error.getCode() : null;
    if (NOT_FOUND.equals(code)
        || (UNAVAILABLE.equals(code) && targetExists != null && !targetExists.getAsBoolean())) {
      return Optional.empty();
    }
    String detail = error != null ? code + ": " + error.getMessage() : response.message();
    throw new LiveKitException("LiveKit " + action + " failed: HTTP " + response.code() + " " + detail);
  }

  private <T> List<T> executeList(String action, Call<List<T>> call) {
    return execute(action, call).orElse(List.of());
  }

  // LiveKit ignores names it does not know, so a typo would silently take the permission away
  private static void requireKnownSources(List<String> sources) {
    for (String source : sources) {
      if (!TRACK_SOURCES.containsKey(source)) {
        throw new IllegalArgumentException("Unknown LiveKit publish source: " + source);
      }
    }
  }
}
