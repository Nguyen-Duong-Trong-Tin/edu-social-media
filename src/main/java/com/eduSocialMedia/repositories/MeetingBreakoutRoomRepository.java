package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.repositories.entities.MeetingBreakoutRoomEntity;

/**
 * A room is open until closedAt is set, also during the last minute after people are told to go back.
 */
public interface MeetingBreakoutRoomRepository extends JpaRepository<MeetingBreakoutRoomEntity, Long> {
  boolean existsBySessionIdAndClosedAtIsNull(Long sessionId);

  int countBySessionId(Long sessionId);

  @EntityGraph(attributePaths = { "assignments", "assignments.user" })
  List<MeetingBreakoutRoomEntity> findAllBySessionIdAndClosedAtIsNullOrderByIdAsc(Long sessionId);

  @EntityGraph(attributePaths = { "session", "session.meeting", "session.meeting.host", "session.meeting.group" })
  List<MeetingBreakoutRoomEntity> findAllByClosedAtIsNull();

  @EntityGraph(attributePaths = { "assignments", "assignments.user" })
  Optional<MeetingBreakoutRoomEntity> findByIdAndSessionIdAndClosedAtIsNull(Long id, Long sessionId);

  /**
   * Returns 0 when there is no open room, or when they are closing already.
   */
  @Transactional
  @Modifying
  @Query("update MeetingBreakoutRoomEntity r set r.closesAt = :closesAt, r.updatedAt = current_timestamp"
      + " where r.session.id = :sessionId and r.closedAt is null and r.closesAt is null")
  int startClosing(@Param("sessionId") Long sessionId, @Param("closesAt") LocalDateTime closesAt);

  @Transactional
  @Modifying
  @Query("update MeetingBreakoutRoomEntity r set r.closedAt = :now, r.updatedAt = current_timestamp"
      + " where r.id = :id and r.closedAt is null")
  void markClosed(@Param("id") Long id, @Param("now") LocalDateTime now);
}
