package com.eduSocialMedia.services.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingNotesRepository;
import com.eduSocialMedia.repositories.MeetingRecordingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import livekit.LivekitModels.ParticipantInfo;
import livekit.LivekitModels.TrackInfo;
import livekit.LivekitModels.TrackSource;

/**
 * Also covers how MeetingRoomStateServiceImpl reads and changes participant metadata.
 */
class MeetingRoomControlServiceImplTest {
  private static final String ROOM = "room";

  private final LiveKitService liveKitService = mock(LiveKitService.class);
  private final MeetingRoomStateServiceImpl stateService = new MeetingRoomStateServiceImpl(
      mock(MeetingSessionRepository.class), mock(MeetingRecordingRepository.class), mock(MeetingNotesRepository.class),
      liveKitService, new ObjectMapper());
  private final MeetingRoomControlServiceImpl controlService = new MeetingRoomControlServiceImpl(liveKitService,
      stateService, new MeetingAccessUtil(mock(MeetingParticipantRepository.class),
          mock(MeetingAdmissionRepository.class), mock(GroupMembershipUtil.class)));

  private final ParticipantInfo host = person("user-1", "{\"role\":\"HOST\"}");
  private final ParticipantInfo member = person("user-2", "{\"role\":\"PARTICIPANT\",\"handRaisedAt\":5}");
  private final ParticipantInfo broken = person("user-3", "{oops");
  private final ParticipantInfo recorder = person("EG_1", "");

  @Test
  void settingsReachOnlyPeopleWithoutHostRights() {
    when(liveKitService.listParticipants(ROOM)).thenReturn(List.of(host, member, broken, recorder));

    controlService.applyPublishSettings(MeetingEntity.builder().allowMicrophone(false).build(), ROOM);

    List<String> allowed = List.of("camera", "screen_share", "screen_share_audio");
    for (String identity : List.of("user-2", "user-3")) {
      verify(liveKitService).mutePublishedTrack(ROOM, identity, "mic-" + identity, true);
      verify(liveKitService).updateParticipantPermission(ROOM, identity, allowed);
    }
    verify(liveKitService).listParticipants(ROOM);
    verifyNoMoreInteractions(liveKitService);
  }

  @Test
  void muteAllLeavesHostsAndCamerasAlone() {
    when(liveKitService.listParticipants(ROOM)).thenReturn(List.of(host, member, recorder));

    controlService.muteAllParticipants(ROOM);

    verify(liveKitService).mutePublishedTrack(ROOM, "user-2", "mic-user-2", true);
    verify(liveKitService).listParticipants(ROOM);
    verifyNoMoreInteractions(liveKitService);
  }

  @Test
  void changesOneMetadataFieldAndKeepsTheRest() throws Exception {
    stateService.updateRole(ROOM, member, MeetingRoleEnum.CO_HOST);
    assertThat(writtenTo("user-2")).containsEntry("role", "CO_HOST").containsEntry("handRaisedAt", 5);

    stateService.updateRole(ROOM, broken, MeetingRoleEnum.CO_HOST);
    assertThat(writtenTo("user-3")).containsEntry("role", "CO_HOST").containsEntry("userId", 3)
        .containsEntry("fullName", "name of user-3").containsEntry("guest", false).containsEntry("handRaisedAt", null);
  }

  @Test
  void raisingARaisedHandKeepsItsPlaceInTheQueue() throws Exception {
    stateService.updateHand(ROOM, member, true);
    stateService.updateHand(ROOM, host, false);
    verify(liveKitService, never()).updateParticipantMetadata(any(), any(), any());

    stateService.updateHand(ROOM, member, false);
    assertThat(writtenTo("user-2")).containsEntry("handRaisedAt", null);
    stateService.updateHand(ROOM, host, true);
    assertThat(writtenTo("user-1").get("handRaisedAt")).isInstanceOf(Long.class);
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> writtenTo(String identity) throws Exception {
    ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
    verify(liveKitService).updateParticipantMetadata(eq(ROOM), eq(identity), json.capture());
    return new ObjectMapper().readValue(json.getValue(), Map.class);
  }

  private static ParticipantInfo person(String identity, String metadata) {
    return ParticipantInfo.newBuilder().setIdentity(identity).setName("name of " + identity).setMetadata(metadata)
        .addTracks(TrackInfo.newBuilder().setSid("mic-" + identity).setSource(TrackSource.MICROPHONE))
        .addTracks(TrackInfo.newBuilder().setSid("cam-" + identity).setSource(TrackSource.CAMERA))
        .addTracks(TrackInfo.newBuilder().setSid("off-" + identity).setSource(TrackSource.MICROPHONE).setMuted(true))
        .build();
  }
}
