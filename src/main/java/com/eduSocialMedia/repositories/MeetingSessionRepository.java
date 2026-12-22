package com.eduSocialMedia.repositories;

import java.time.LocalDate;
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

  long countByEndedAtIsNull();

  /**
   * Meetings that were never held are missing from the result.
   */
  @Query("select s.meeting.id as meetingId, count(s) as sessionCount, max(s.startedAt) as lastSessionAt"
      + " from MeetingSessionEntity s where s.meeting.id in :meetingIds group by s.meeting.id")
  List<MeetingSessionSummary> summarize(@Param("meetingIds") Collection<Long> meetingIds);

  /**
   * Sessions by the day they started, with their total length. Running sessions count until now, days without any
   * are missing from the result.
   */
  @Query(value = "select cast(started_at as date) as day, count(*) as sessions,"
      + " cast(sum(greatest(0, extract(epoch from coalesce(ended_at, :now) - started_at))) as bigint) as seconds"
      + " from meeting_sessions where started_at >= :from group by cast(started_at as date)", nativeQuery = true)
  List<DailySessions> countByDay(@Param("from") LocalDateTime from, @Param("now") LocalDateTime now);

  interface MeetingSessionSummary {
    Long getMeetingId();

    Integer getSessionCount();

    LocalDateTime getLastSessionAt();
  }

  interface DailySessions {
    LocalDate getDay();

    Integer getSessions();

    Long getSeconds();
  }
}
