package com.eduSocialMedia.services.impls;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;

import livekit.LivekitModels.ParticipantInfo;
import livekit.LivekitModels.TrackInfo;

@Service
public class MeetingRoomControlServiceImpl implements MeetingRoomControlService {
  private static final String MICROPHONE = "microphone";
  private static final List<String> ALL_SOURCES = List.of("camera", MICROPHONE, "screen_share", "screen_share_audio");

  private final LiveKitService liveKitService;
  private final MeetingRoomStateService meetingRoomStateService;
  private final MeetingAccessUtil meetingAccessUtil;

  public MeetingRoomControlServiceImpl(LiveKitService liveKitService,
      MeetingRoomStateService meetingRoomStateService, MeetingAccessUtil meetingAccessUtil) {
    this.liveKitService = liveKitService;
    this.meetingRoomStateService = meetingRoomStateService;
    this.meetingAccessUtil = meetingAccessUtil;
  }

  @Override
  public void muteTracks(String roomName, ParticipantInfo participant, Collection<String> sources) {
    for (TrackInfo track : participant.getTracksList()) {
      if (!track.getMuted() && sources.contains(track.getSource().name().toLowerCase(Locale.ROOT))) {
        this.liveKitService.mutePublishedTrack(roomName, participant.getIdentity(), track.getSid(), true);
      }
    }
  }

  @Override
  public void muteAllParticipants(String roomName) {
    for (ParticipantInfo participant : listWithoutHostRights(roomName)) {
      muteTracks(roomName, participant, List.of(MICROPHONE));
    }
  }

  @Override
  public void applyRole(MeetingEntity meeting, String roomName, ParticipantInfo participant, MeetingRoleEnum role) {
    this.meetingRoomStateService.updateRole(roomName, participant, role);
    applySources(roomName, participant, this.meetingAccessUtil.publishSources(meeting, role));
  }

  @Override
  public void applyPublishSettings(MeetingEntity meeting, String roomName) {
    List<String> allowed = this.meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.PARTICIPANT);
    for (ParticipantInfo participant : listWithoutHostRights(roomName)) {
      applySources(roomName, participant, allowed);
    }
  }

  private void applySources(String roomName, ParticipantInfo participant, List<String> allowed) {
    // Muted first: once the permission is gone LiveKit drops the track, and muting it would fail
    muteTracks(roomName, participant, ALL_SOURCES.stream().filter(source -> !allowed.contains(source)).toList());
    this.liveKitService.updateParticipantPermission(roomName, participant.getIdentity(), allowed);
  }

  private List<ParticipantInfo> listWithoutHostRights(String roomName) {
    return this.liveKitService.listParticipants(roomName).stream()
        .filter(participant -> LiveKitIdentityUtil.isPerson(participant.getIdentity()))
        .filter(participant -> this.meetingRoomStateService.roleOf(participant) == MeetingRoleEnum.PARTICIPANT)
        .toList();
  }
}
