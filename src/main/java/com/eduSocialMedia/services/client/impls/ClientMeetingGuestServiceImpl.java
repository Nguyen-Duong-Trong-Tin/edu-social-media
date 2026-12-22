package com.eduSocialMedia.services.client.impls;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.GuestAdmissionResponseDto;
import com.eduSocialMedia.dtos.meetings.GuestRequestResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingPublicInfoDto;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.enums.MeetingTrackSourceEnum;
import com.eduSocialMedia.repositories.MeetingGuestRequestRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingGuestRequestEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingRoomControlService;
import com.eduSocialMedia.services.MeetingRoomStateService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.client.ClientMeetingGuestService;
import com.eduSocialMedia.utils.GuestRequestLimitUtil;
import com.eduSocialMedia.utils.LiveKitIdentityUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil;
import com.eduSocialMedia.utils.LiveMeetingAccessUtil.Access;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.ParticipantInfo;

/**
 * Not transactional: some methods call LiveKit, which must not hold a database connection.
 */
@Service
public class ClientMeetingGuestServiceImpl implements ClientMeetingGuestService {
  private static final int MIN_NAME_LENGTH = 2;
  private static final int MAX_NAME_LENGTH = 50;
  private static final int KEY_BYTES = 32;

  private final SecureRandom random = new SecureRandom();
  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final MeetingGuestRequestRepository guestRequestRepository;
  private final LiveMeetingAccessUtil liveMeetingAccessUtil;
  private final MeetingAccessUtil meetingAccessUtil;
  private final GuestRequestLimitUtil guestRequestLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final MeetingRoomStateService meetingRoomStateService;
  private final MeetingRoomControlService meetingRoomControlService;
  private final LiveKitService liveKitService;
  private final RealtimeService realtimeService;

  ClientMeetingGuestServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, MeetingGuestRequestRepository guestRequestRepository,
      LiveMeetingAccessUtil liveMeetingAccessUtil, MeetingAccessUtil meetingAccessUtil,
      GuestRequestLimitUtil guestRequestLimitUtil, MeetingTimeUtil meetingTimeUtil,
      MeetingRoomStateService meetingRoomStateService, MeetingRoomControlService meetingRoomControlService,
      LiveKitService liveKitService, RealtimeService realtimeService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.guestRequestRepository = guestRequestRepository;
    this.liveMeetingAccessUtil = liveMeetingAccessUtil;
    this.meetingAccessUtil = meetingAccessUtil;
    this.guestRequestLimitUtil = guestRequestLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.meetingRoomStateService = meetingRoomStateService;
    this.meetingRoomControlService = meetingRoomControlService;
    this.liveKitService = liveKitService;
    this.realtimeService = realtimeService;
  }

  @Override
  public ResponseEntity<ResponseDto<MeetingPublicInfoDto>> findPublicInfo(String code) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    boolean allowsGuests = allowsGuests(meeting);
    return ResponseDto.success(MeetingPublicInfoDto.builder()
        .title(allowsGuests ? meeting.getTitle() : null)
        .allowGuests(allowsGuests)
        .live(findActiveSession(meeting) != null)
        .build());
  }

  @Override
  public ResponseEntity<ResponseDto<GuestAdmissionResponseDto>> create(String code, String displayName, String ip) {
    // Invisible characters could make one name look like another
    String name = displayName.replaceAll("[\\p{Cc}\\p{Cf}]", "").strip();
    if (name.length() < MIN_NAME_LENGTH || name.length() > MAX_NAME_LENGTH) {
      return ResponseDto.badRequest(List.of("Display name must be 2 to 50 characters long"));
    }
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!allowsGuests(meeting)) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.GUESTS_NOT_ALLOWED));
    }
    MeetingSessionEntity session = findActiveSession(meeting);
    if (session == null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    LocalDateTime now = this.meetingTimeUtil.now();
    if (!this.guestRequestLimitUtil.tryAcquire(ip, now)) {
      return ResponseDto.tooManyRequests(List.of(MeetingErrorCode.TOO_MANY_REQUESTS));
    }

    byte[] key = new byte[KEY_BYTES];
    this.random.nextBytes(key);
    MeetingGuestRequestEntity request = this.guestRequestRepository.save(MeetingGuestRequestEntity.builder()
        .session(session)
        .guestKey(HexFormat.of().formatHex(key))
        .displayName(name)
        .status(MeetingAdmissionStatusEnum.PENDING)
        .build());
    sendToHosts(meeting, null, RealtimeEventType.JOIN_REQUEST_CREATED,
        new MeetingEventData.JoinRequestCreated(null, name, null, now, true, request.getId()));
    return ResponseDto.created(GuestAdmissionResponseDto.builder()
        .guestKey(request.getGuestKey())
        .status(request.getStatus())
        .build());
  }

  @Override
  public ResponseEntity<ResponseDto<GuestAdmissionResponseDto>> findMine(String code, String guestKey) {
    MeetingGuestRequestEntity request = findRequest(code, guestKey);
    if (request == null) {
      return ResponseDto.notFound("Guest request not found");
    }
    MeetingSessionEntity session = request.getSession();
    if (session.getEndedAt() != null) {
      return ResponseDto.conflict(List.of(MeetingErrorCode.MEETING_NOT_LIVE));
    }
    GuestAdmissionResponseDto responseDto = GuestAdmissionResponseDto.builder()
        .guestKey(guestKey)
        .status(request.getStatus())
        .build();
    if (request.getStatus() != MeetingAdmissionStatusEnum.ADMITTED) {
      return ResponseDto.success(responseDto);
    }

    MeetingEntity meeting = session.getMeeting();
    String roomName = session.getLivekitRoom();
    String identity = LiveKitIdentityUtil.identityOfGuest(request.getId());
    this.liveKitService.ensureRoom(roomName, this.meetingRoomStateService.buildRoomMetadata(meeting, session));
    responseDto.setServerUrl(this.liveKitService.getClientUrl());
    responseDto.setToken(this.liveKitService.createJoinToken(roomName, identity, request.getDisplayName(),
        this.meetingRoomStateService.buildGuestMetadata(request.getDisplayName()),
        this.meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.PARTICIPANT)));
    responseDto.setIdentity(identity);
    responseDto.setRoomName(roomName);
    responseDto.setSessionId(session.getId());
    responseDto.setAllowMicrophone(meeting.getAllowMicrophone());
    responseDto.setAllowCamera(meeting.getAllowCamera());
    responseDto.setMuteOnEntry(meeting.getMuteOnEntry());
    return ResponseDto.success(responseDto);
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> cancelMine(String code, String guestKey) {
    MeetingGuestRequestEntity request = findRequest(code, guestKey);
    if (request == null) {
      return ResponseDto.notFound("Guest request not found");
    }
    if (this.guestRequestRepository.deleteByIdAndStatus(request.getId(), MeetingAdmissionStatusEnum.PENDING) > 0) {
      sendToHosts(request.getSession().getMeeting(), null, RealtimeEventType.JOIN_REQUEST_CANCELED,
          new MeetingEventData.JoinRequestCanceled(null, request.getId()));
    }
    return ResponseDto.success(null);
  }

  @Override
  public ResponseEntity<ResponseDto<List<GuestRequestResponseDto>>> findPending(String code, UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> ResponseDto.success(this.guestRequestRepository
        .findAllBySessionIdAndStatusOrderByIdAsc(access.session().getId(), MeetingAdmissionStatusEnum.PENDING)
        .stream().map(ClientMeetingGuestServiceImpl::toDto).toList()));
  }

  @Override
  public ResponseEntity<ResponseDto<GuestRequestResponseDto>> approve(String code, Long id, UserEntity me) {
    return resolve(code, id, MeetingAdmissionStatusEnum.ADMITTED, me);
  }

  @Override
  public ResponseEntity<ResponseDto<GuestRequestResponseDto>> deny(String code, Long id, UserEntity me) {
    return resolve(code, id, MeetingAdmissionStatusEnum.DENIED, me);
  }

  private ResponseEntity<ResponseDto<GuestRequestResponseDto>> resolve(String code, Long id,
      MeetingAdmissionStatusEnum decision, UserEntity me) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      MeetingGuestRequestEntity request = findInSession(access, id);
      // Also when another host was faster or the guest canceled
      if (request == null || this.guestRequestRepository.resolve(id, MeetingAdmissionStatusEnum.PENDING, decision, me,
          this.meetingTimeUtil.now()) == 0) {
        return ResponseDto.notFound("Guest request not found");
      }
      request.setStatus(decision);
      sendToHosts(access.meeting(), me, RealtimeEventType.JOIN_REQUEST_RESOLVED,
          new MeetingEventData.JoinRequestResolved(null, id, decision, me.getFullName()));
      return ResponseDto.success(toDto(request));
    });
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> mute(String code, Long id, MeetingTrackSourceEnum sourceOrNull,
      UserEntity me) {
    return withGuestInRoom(code, id, me, (access, guest) -> this.meetingRoomControlService.muteTracks(
        access.session().getLivekitRoom(), guest,
        (sourceOrNull == null ? MeetingTrackSourceEnum.MICROPHONE : sourceOrNull).getLivekitSources()));
  }

  @Override
  public ResponseEntity<ResponseDto<Object>> remove(String code, Long id, UserEntity me) {
    return withGuestInRoom(code, id, me, (access, guest) -> {
      // Saved before they are disconnected, or their browser could rejoin in between
      this.guestRequestRepository.resolve(id, MeetingAdmissionStatusEnum.ADMITTED, MeetingAdmissionStatusEnum.REMOVED,
          me, this.meetingTimeUtil.now());
      this.liveKitService.removeParticipant(access.session().getLivekitRoom(), guest.getIdentity());
    });
  }

  private ResponseEntity<ResponseDto<Object>> withGuestInRoom(String code, Long id, UserEntity me,
      GuestAction action) {
    return this.liveMeetingAccessUtil.asHost(code, me, access -> {
      ParticipantInfo guest = findInSession(access, id) == null ? null
          : this.liveKitService.getParticipant(access.session().getLivekitRoom(),
              LiveKitIdentityUtil.identityOfGuest(id)).orElse(null);
      if (guest == null) {
        return ResponseDto.conflict(List.of(MeetingErrorCode.PARTICIPANT_NOT_IN_ROOM));
      }
      action.run(access, guest);
      return ResponseDto.success(null);
    });
  }

  private static boolean allowsGuests(MeetingEntity meeting) {
    return Boolean.TRUE.equals(meeting.getAllowGuests())
        && meeting.getAccessType() != MeetingAccessTypeEnum.RESTRICTED;
  }

  private MeetingSessionEntity findActiveSession(MeetingEntity meeting) {
    return this.meetingSessionRepository.findFirstByMeetingIdAndEndedAtIsNull(meeting.getId()).orElse(null);
  }

  private MeetingGuestRequestEntity findRequest(String code, String guestKey) {
    return this.guestRequestRepository.findByGuestKey(guestKey)
        .filter(request -> request.getSession().getMeeting().getCode().equals(code)
            && !Boolean.TRUE.equals(request.getSession().getMeeting().getIsDeleted()))
        .orElse(null);
  }

  private MeetingGuestRequestEntity findInSession(Access access, Long id) {
    return this.guestRequestRepository.findByIdAndSessionId(id, access.session().getId()).orElse(null);
  }

  private void sendToHosts(MeetingEntity meeting, UserEntity exceptOrNull, String type, Object data) {
    List<Long> hostIds = this.meetingAccessUtil.findHostUserIds(meeting).stream()
        .filter(hostId -> exceptOrNull == null || !hostId.equals(exceptOrNull.getId()))
        .toList();
    this.realtimeService.sendToUsers(hostIds,
        RealtimeEventDto.of(type, meeting.getCode(), data, this.meetingTimeUtil.now()));
  }

  private static GuestRequestResponseDto toDto(MeetingGuestRequestEntity request) {
    return GuestRequestResponseDto.builder()
        .id(request.getId())
        .displayName(request.getDisplayName())
        .status(request.getStatus())
        .requestedAt(request.getCreatedAt())
        .build();
  }

  @FunctionalInterface
  private interface GuestAction {
    void run(Access access, ParticipantInfo guest);
  }
}
