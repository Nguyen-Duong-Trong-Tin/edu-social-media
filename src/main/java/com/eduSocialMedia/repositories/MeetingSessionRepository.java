package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

public interface MeetingSessionRepository extends JpaRepository<MeetingSessionEntity, Long> {
  Optional<MeetingSessionEntity> findFirstByMeetingIdAndEndedAtIsNull(Long meetingId);

  List<MeetingSessionEntity> findAllByMeetingIdInAndEndedAtIsNull(Collection<Long> meetingIds);

  Optional<MeetingSessionEntity> findByLivekitRoom(String livekitRoom);

  List<MeetingSessionEntity> findAllByEndedAtIsNull();

  List<MeetingSessionEntity> findAllByMeetingIdOrderByStartedAtDesc(Long meetingId);
}
