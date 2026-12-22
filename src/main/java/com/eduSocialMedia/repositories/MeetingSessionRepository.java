package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;

public interface MeetingSessionRepository extends JpaRepository<MeetingSessionEntity, Long> {
  Optional<MeetingSessionEntity> findFirstByMeetingIdAndEndedAtIsNull(Long meetingId);

  List<MeetingSessionEntity> findAllByMeetingIdInAndEndedAtIsNull(Collection<Long> meetingIds);

  Optional<MeetingSessionEntity> findByLivekitRoom(String livekitRoom);

  List<MeetingSessionEntity> findAllByEndedAtIsNull();

  @EntityGraph(attributePaths = { "meeting", "startedBy" })
  List<MeetingSessionEntity> findAllByMeetingIdOrderByStartedAtDesc(Long meetingId);

  @EntityGraph(attributePaths = { "meeting", "startedBy" })
  Page<MeetingSessionEntity> findAllByMeetingGroupIdAndMeetingIsDeletedFalse(Long groupId, Pageable pageable);

  Optional<MeetingSessionEntity> findByIdAndMeetingId(Long id, Long meetingId);

  /**
   * Ends the session unless it already ended. Returns 1 for the only caller that ended it, 0 for the others.
   */
  @Modifying
  @Query("update MeetingSessionEntity s set s.endedAt = :endedAt, s.updatedAt = current_timestamp"
      + " where s.id = :id and s.endedAt is null")
  int markEnded(@Param("id") Long id, @Param("endedAt") LocalDateTime endedAt);
}
