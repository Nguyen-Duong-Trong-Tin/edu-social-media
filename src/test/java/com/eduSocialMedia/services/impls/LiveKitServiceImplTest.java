package com.eduSocialMedia.services.impls;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.eduSocialMedia.exceptions.LiveKitException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import io.livekit.server.EgressServiceClient;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitEgress.EgressInfo;
import livekit.LivekitEgress.EncodedFileOutput;
import livekit.LivekitEgress.EncodedFileType;
import livekit.LivekitEgress.EncodingOptionsPreset;
import livekit.LivekitEgress.S3Upload;
import livekit.LivekitModels;
import livekit.LivekitModels.TrackSource;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

class LiveKitServiceImplTest {
  private static final String API_KEY = "test-key";
  // HS256 needs at least 256 bits of secret to verify with nimbus
  private static final String API_SECRET = "test-secret-0123456789abcdef0123456789abcdef";
  private static final String ROOM = "abc-defg-hij-k3x9q2";
  private static final String IDENTITY = "user-7";

  private static final S3Upload UPLOAD = S3Upload.newBuilder().setEndpoint("http://minio:9000").setBucket("b").build();

  private RoomServiceClient roomServiceClient;
  private EgressServiceClient egressServiceClient;
  private LiveKitServiceImpl liveKitService;

  @BeforeEach
  void setUp() {
    roomServiceClient = mock(RoomServiceClient.class);
    egressServiceClient = mock(EgressServiceClient.class);
    liveKitService = new LiveKitServiceImpl(roomServiceClient, egressServiceClient, UPLOAD, "ws://localhost:7880",
        API_KEY, API_SECRET, 300, 120, 100);
  }

  @Test
  void joinTokenCarriesIdentityGrantsAndMetadata() throws ParseException, JOSEException {
    String metadata = "{\"userId\":7,\"fullName\":\"Nguyễn Văn A\",\"avatar\":null,\"role\":\"PARTICIPANT\"}";
    long before = System.currentTimeMillis();

    String token = liveKitService.createJoinToken(ROOM, IDENTITY, "Nguyễn Văn A", metadata,
        List.of("camera", "microphone"));

    SignedJWT jwt = SignedJWT.parse(token);
    assertTrue(jwt.verify(new MACVerifier(API_SECRET)));
    JWTClaimsSet claims = jwt.getJWTClaimsSet();
    assertEquals(IDENTITY, claims.getSubject());
    assertEquals(API_KEY, claims.getIssuer());
    assertEquals("Nguyễn Văn A", claims.getStringClaim("name"));
    assertEquals(metadata, claims.getStringClaim("metadata"));

    Map<String, Object> video = claims.getJSONObjectClaim("video");
    assertEquals(ROOM, video.get("room"));
    assertEquals(true, video.get("roomJoin"));
    assertEquals(List.of("camera", "microphone"), video.get("canPublishSources"));
    assertEquals(true, video.get("canPublish"));
    assertEquals(true, video.get("canSubscribe"));
    assertEquals(true, video.get("canPublishData"));
    assertEquals(false, video.get("canUpdateOwnMetadata"));
    assertFalse(video.containsKey("roomAdmin"));

    // 10 minutes; the JWT keeps whole seconds
    long ttlMs = claims.getExpirationTime().getTime() - before;
    assertTrue(ttlMs > 598_000 && ttlMs <= 601_000, "token lifetime was " + ttlMs + " ms");
  }

  @Test
  void joinTokenWithoutSourcesCannotPublish() throws ParseException {
    String token = liveKitService.createJoinToken(ROOM, IDENTITY, "A", "{}", List.of());

    Map<String, Object> video = SignedJWT.parse(token).getJWTClaimsSet().getJSONObjectClaim("video");
    assertEquals(false, video.get("canPublish"));
    assertEquals(List.of(), video.get("canPublishSources"));
    assertEquals(true, video.get("canSubscribe"));
    assertEquals(true, video.get("canPublishData"));
  }

  @Test
  void joinTokenRejectsUnknownSource() {
    assertThrows(IllegalArgumentException.class,
        () -> liveKitService.createJoinToken(ROOM, IDENTITY, "A", "{}", List.of("Camera")));
  }

  @Test
  void ensureRoomUsesMeetingSettings() throws IOException {
    Call<LivekitModels.Room> call = respond(Response.success(LivekitModels.Room.getDefaultInstance()));
    when(roomServiceClient.createRoom(any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(call);

    liveKitService.ensureRoom(ROOM, "{\"meetingId\":12}");

    verify(roomServiceClient).createRoom(ROOM, 300, 100, null, "{\"meetingId\":12}", null, null, null, 120);
  }

  @Test
  void roomExistsWhenLiveKitListsIt() throws IOException {
    Call<List<LivekitModels.Room>> found = respond(
        Response.success(List.of(LivekitModels.Room.newBuilder().setName(ROOM).build())));
    Call<List<LivekitModels.Room>> none = respond(Response.success(List.of()));
    when(roomServiceClient.listRooms(List.of(ROOM))).thenReturn(found);
    when(roomServiceClient.listRooms(List.of("other-room"))).thenReturn(none);

    assertTrue(liveKitService.roomExists(ROOM));
    assertFalse(liveKitService.roomExists("other-room"));
  }

  @Test
  void permissionUpdateMapsSourcesAndKeepsSubscribeAndData() throws IOException {
    Call<LivekitModels.ParticipantInfo> call = respond(
        Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
    when(roomServiceClient.updateParticipant(any(), any(), any(), any(), any(LivekitModels.ParticipantPermission.class)))
        .thenReturn(call);

    liveKitService.updateParticipantPermission(ROOM, IDENTITY, List.of("microphone", "screen_share"));

    ArgumentCaptor<LivekitModels.ParticipantPermission> permission = ArgumentCaptor
        .forClass(LivekitModels.ParticipantPermission.class);
    verify(roomServiceClient).updateParticipant(eq(ROOM), eq(IDENTITY), isNull(), isNull(), permission.capture());
    assertTrue(permission.getValue().getCanPublish());
    assertEquals(List.of(TrackSource.MICROPHONE, TrackSource.SCREEN_SHARE),
        permission.getValue().getCanPublishSourcesList());
    assertTrue(permission.getValue().getCanSubscribe());
    assertTrue(permission.getValue().getCanPublishData());
    assertFalse(permission.getValue().getCanUpdateMetadata());
  }

  @Test
  void sendDataIsReliableAndGoesToWholeRoomWithoutDestinations() throws IOException {
    Call<Void> call = respond(Response.success(null));
    when(roomServiceClient.sendData(any(), any(), any(), any(), any(), any())).thenReturn(call);

    liveKitService.sendData(ROOM, "chat", "{\"type\":\"MESSAGE_CREATED\"}", null);

    verify(roomServiceClient).sendData(eq(ROOM), aryEq("{\"type\":\"MESSAGE_CREATED\"}".getBytes(StandardCharsets.UTF_8)),
        eq(LivekitModels.DataPacket.Kind.RELIABLE), eq(List.of()), eq(List.of()), eq("chat"));
  }

  @Test
  void missingParticipantGivesEmptyResult() throws IOException {
    Call<LivekitModels.ParticipantInfo> call = respond(notFound("participant not found"));
    when(roomServiceClient.getParticipant(ROOM, IDENTITY)).thenReturn(call);

    assertEquals(Optional.empty(), liveKitService.getParticipant(ROOM, IDENTITY));
  }

  @Test
  void missingRoomGivesNoParticipants() throws IOException {
    Call<List<LivekitModels.ParticipantInfo>> call = respond(notFound("room not found"));
    when(roomServiceClient.listParticipants(ROOM)).thenReturn(call);

    assertEquals(List.of(), liveKitService.listParticipants(ROOM));
  }

  @Test
  void removingMissingParticipantDoesNothing() throws IOException {
    Call<Void> call = respond(notFound("participant not found"));
    when(roomServiceClient.removeParticipant(ROOM, IDENTITY)).thenReturn(call);

    assertDoesNotThrow(() -> liveKitService.removeParticipant(ROOM, IDENTITY));
  }

  @Test
  void mutingParticipantWhoLeftDoesNothing() throws IOException {
    // LiveKit answers "unavailable" instead of not_found when the participant is gone
    Call<LivekitModels.TrackInfo> mute = respond(unavailable());
    Call<LivekitModels.ParticipantInfo> lookup = respond(notFound("participant does not exist"));
    when(roomServiceClient.mutePublishedTrack(ROOM, IDENTITY, "TR_1", true)).thenReturn(mute);
    when(roomServiceClient.getParticipant(ROOM, IDENTITY)).thenReturn(lookup);

    assertDoesNotThrow(() -> liveKitService.mutePublishedTrack(ROOM, IDENTITY, "TR_1", true));
  }

  @Test
  void unavailableWhileParticipantIsStillThereThrows() throws IOException {
    Call<LivekitModels.TrackInfo> mute = respond(unavailable());
    Call<LivekitModels.ParticipantInfo> lookup = respond(
        Response.success(LivekitModels.ParticipantInfo.newBuilder().setIdentity(IDENTITY).build()));
    when(roomServiceClient.mutePublishedTrack(ROOM, IDENTITY, "TR_1", true)).thenReturn(mute);
    when(roomServiceClient.getParticipant(ROOM, IDENTITY)).thenReturn(lookup);

    assertThrows(LiveKitException.class, () -> liveKitService.mutePublishedTrack(ROOM, IDENTITY, "TR_1", true));
  }

  @Test
  void sendingDataToClosedRoomDoesNothing() throws IOException {
    Call<Void> send = respond(unavailable());
    Call<List<LivekitModels.Room>> lookup = respond(Response.success(List.of()));
    when(roomServiceClient.sendData(any(), any(), any(), any(), any(), any())).thenReturn(send);
    when(roomServiceClient.listRooms(List.of(ROOM))).thenReturn(lookup);

    assertDoesNotThrow(() -> liveKitService.sendData(ROOM, "chat", "{}", List.of()));
  }

  @Test
  void recordsTheSpeakerLayoutToTheStorageSeenByTheRecorder() throws IOException {
    Call<EgressInfo> call = respond(Response.success(EgressInfo.newBuilder().setEgressId("EG_1").build()));
    when(egressServiceClient.startRoomCompositeEgress(any(), any(EncodedFileOutput.class), any(), any()))
        .thenReturn(call);

    assertEquals("EG_1", liveKitService.startRoomCompositeMp4(ROOM, "recordings/a.mp4").getEgressId());

    ArgumentCaptor<EncodedFileOutput> file = ArgumentCaptor.forClass(EncodedFileOutput.class);
    verify(egressServiceClient).startRoomCompositeEgress(eq(ROOM), file.capture(), eq("speaker"),
        eq(EncodingOptionsPreset.H264_720P_30));
    assertEquals(EncodedFileType.MP4, file.getValue().getFileType());
    assertEquals("recordings/a.mp4", file.getValue().getFilepath());
    assertEquals(UPLOAD, file.getValue().getS3());
  }

  @Test
  void recordingARoomThatIsGoneFails() throws IOException {
    Call<EgressInfo> call = respond(notFound("requested room does not exist"));
    when(egressServiceClient.startRoomCompositeEgress(any(), any(EncodedFileOutput.class), any(), any()))
        .thenReturn(call);

    assertThrows(LiveKitException.class, () -> liveKitService.startRoomCompositeMp4(ROOM, "a.mp4"));
  }

  @Test
  void stoppingARecordingThatHasStoppedDoesNothing() throws IOException {
    Call<EgressInfo> call = respond(
        error(412, "{\"code\":\"failed_precondition\",\"msg\":\"egress with status EGRESS_COMPLETE cannot be stopped\"}"));
    when(egressServiceClient.stopEgress("EG_1")).thenReturn(call);

    assertDoesNotThrow(() -> liveKitService.stopEgress("EG_1"));
  }

  @Test
  void serverErrorThrowsLiveKitException() throws IOException {
    Call<List<LivekitModels.Room>> call = respond(error(500, "{\"code\":\"internal\",\"msg\":\"boom\"}"));
    when(roomServiceClient.listRooms()).thenReturn(call);

    LiveKitException ex = assertThrows(LiveKitException.class, () -> liveKitService.listRooms());
    assertTrue(ex.getMessage().contains("HTTP 500"), ex.getMessage());
  }

  @Test
  void plain404FromAnotherServerThrowsLiveKitException() throws IOException {
    // e.g. livekit.api_url pointing at a server that is not LiveKit
    Call<LivekitModels.ParticipantInfo> call = respond(error(404, "<html>Not Found</html>"));
    when(roomServiceClient.getParticipant(ROOM, IDENTITY)).thenReturn(call);

    assertThrows(LiveKitException.class, () -> liveKitService.getParticipant(ROOM, IDENTITY));
  }

  @Test
  void networkErrorThrowsLiveKitException() throws IOException {
    @SuppressWarnings("unchecked")
    Call<List<LivekitModels.Room>> call = mock(Call.class);
    IOException cause = new ConnectException("Failed to connect to localhost/127.0.0.1:7880");
    when(call.execute()).thenThrow(cause);
    when(roomServiceClient.listRooms()).thenReturn(call);

    LiveKitException ex = assertThrows(LiveKitException.class, () -> liveKitService.listRooms());
    assertSame(cause, ex.getCause());
  }

  // Build the call before stubbing the client with it: Mockito does not allow nested stubbing
  @SuppressWarnings("unchecked")
  private static <T> Call<T> respond(Response<T> response) throws IOException {
    Call<T> call = mock(Call.class);
    when(call.execute()).thenReturn(response);
    return call;
  }

  private static <T> Response<T> notFound(String message) {
    return error(404, "{\"code\":\"not_found\",\"msg\":\"" + message + "\"}");
  }

  private static <T> Response<T> unavailable() {
    return error(503, "{\"code\":\"unavailable\",\"msg\":\"no response from servers\"}");
  }

  private static <T> Response<T> error(int code, String body) {
    return Response.error(code, ResponseBody.create(body, MediaType.get("application/json")));
  }
}
