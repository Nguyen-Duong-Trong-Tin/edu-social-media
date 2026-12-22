package com.eduSocialMedia.services.impls;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.exceptions.LiveKitException;
import com.eduSocialMedia.repositories.MeetingBreakoutRoomRepository;
import com.eduSocialMedia.repositories.entities.MeetingBreakoutRoomEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.services.LiveKitService;
import com.eduSocialMedia.services.MeetingBreakoutService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import livekit.LivekitModels.Room;
import lombok.extern.slf4j.Slf4j;

/**
 * Not transactional: it calls LiveKit, which must not hold a database connection.
 */
@Slf4j
@Service
public class MeetingBreakoutServiceImpl implements MeetingBreakoutService {
  private static final int RETURN_SECONDS = 30;
  // Longer than the countdown: nobody is cut off while on the way back
  static final Duration DELETE_AFTER = Duration.ofSeconds(60);

  private final MeetingBreakoutRoomRepository breakoutRoomRepository;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final LiveKitService liveKitService;
  private final RealtimeService realtimeService;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final TaskScheduler taskScheduler;

  MeetingBreakoutServiceImpl(MeetingBreakoutRoomRepository breakoutRoomRepository,
      MeetingSessionLifecycleService meetingSessionLifecycleService, LiveKitService liveKitService,
      RealtimeService realtimeService, MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil,
      @Qualifier("taskScheduler") TaskScheduler taskScheduler) {
    this.breakoutRoomRepository = breakoutRoomRepository;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.liveKitService = liveKitService;
    this.realtimeService = realtimeService;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.taskScheduler = taskScheduler;
  }

  @Override
  public boolean close(MeetingEntity meeting, MeetingSessionEntity session) {
    LocalDateTime now = this.meetingTimeUtil.now();
    LocalDateTime closesAt = now.plus(DELETE_AFTER);
    if (this.breakoutRoomRepository.startClosing(session.getId(), closesAt) == 0) {
      return false;
    }

    Set<Long> userIds = new LinkedHashSet<>(this.meetingAccessUtil.findHostUserIds(meeting));
    this.breakoutRoomRepository.findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(session.getId()).stream()
        .flatMap(room -> room.getAssignments().stream())
        .forEach(assignment -> userIds.add(assignment.getUser().getId()));
    this.realtimeService.sendToUsers(userIds, RealtimeEventDto.of(RealtimeEventType.BREAKOUT_CLOSED,
        meeting.getCode(), new MeetingEventData.BreakoutClosed(RETURN_SECONDS), now));
    this.taskScheduler.schedule(() -> deleteClosing(session.getId()),
        this.meetingTimeUtil.atZone(closesAt).toInstant());
    return true;
  }

  @Override
  public void deleteAll(Long sessionId) {
    this.breakoutRoomRepository.findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(sessionId).forEach(this::delete);
  }

  @Override
  public void closeDue() {
    List<MeetingBreakoutRoomEntity> open = this.breakoutRoomRepository.findAllByClosedAtIsNull();
    if (open.isEmpty()) {
      return;
    }
    LocalDateTime now = this.meetingTimeUtil.now();
    Map<Long, List<MeetingBreakoutRoomEntity>> bySession = open.stream()
        .collect(Collectors.groupingBy(room -> room.getSession().getId()));
    Set<String> existing = this.liveKitService.listRooms().stream().map(Room::getName).collect(Collectors.toSet());

    bySession.values().forEach(rooms -> {
      MeetingSessionEntity session = rooms.getFirst().getSession();
      if (session.getEndedAt() != null) {
        rooms.forEach(this::delete);
      } else if (isAbandoned(session, rooms, existing)) {
        log.info("Ending meeting session {}: everybody has left its breakout rooms", session.getId());
        this.meetingSessionLifecycleService.endSession(session, now);
      } else if (rooms.stream().anyMatch(room -> room.getClosesAt() != null)) {
        deleteClosing(session.getId());
      } else if (rooms.stream().anyMatch(room -> room.getEndsAt() != null && !room.getEndsAt().isAfter(now))) {
        close(session.getMeeting(), session);
      }
    });
  }

  /**
   * An empty room stays for a while, so nobody is on the way from one to another when all of them are gone.
   */
  private static boolean isAbandoned(MeetingSessionEntity session, List<MeetingBreakoutRoomEntity> rooms,
      Set<String> existing) {
    return !existing.contains(session.getLivekitRoom())
        && rooms.stream().noneMatch(room -> existing.contains(room.getLivekitRoom()));
  }

  private void deleteClosing(Long sessionId) {
    LocalDateTime now = this.meetingTimeUtil.now();
    this.breakoutRoomRepository.findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(sessionId).stream()
        .filter(room -> room.getClosesAt() != null && !room.getClosesAt().isAfter(now))
        .forEach(this::delete);
  }

  private void delete(MeetingBreakoutRoomEntity room) {
    try {
      this.liveKitService.deleteRoom(room.getLivekitRoom());
      this.breakoutRoomRepository.markClosed(room.getId(), this.meetingTimeUtil.now());
    } catch (LiveKitException ex) {
      // Tried again by the job
      log.warn("Could not delete breakout room {}: {}", room.getId(), ex.getMessage());
    }
  }
}
