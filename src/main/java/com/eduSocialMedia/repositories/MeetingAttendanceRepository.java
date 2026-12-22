package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;

public interface MeetingAttendanceRepository extends JpaRepository<MeetingAttendanceEntity, Long> {
  Optional<MeetingAttendanceEntity> findByParticipantSid(String participantSid);

  @EntityGraph(attributePaths = "user")
  List<MeetingAttendanceEntity> findAllBySessionId(Long sessionId);

  List<MeetingAttendanceEntity> findAllBySessionIdAndLeftAtIsNull(Long sessionId);

  @Query("select count(a) from MeetingAttendanceEntity a where a.leftAt is null and a.session.endedAt is null")
  long countInLiveSessions();

  boolean existsBySessionIdAndUserId(Long sessionId, Long userId);

  @Query("select distinct a.session.id from MeetingAttendanceEntity a"
      + " where a.meeting.id = :meetingId and a.user.id = :userId")
  Set<Long> findSessionIds(@Param("meetingId") Long meetingId, @Param("userId") Long userId);

  /**
   * Attendances still open although their session has ended.
   */
  @Query("select a from MeetingAttendanceEntity a join fetch a.session s"
      + " where a.leftAt is null and s.endedAt is not null")
  List<MeetingAttendanceEntity> findAllOpenInEndedSessions();

  /**
   * How many different users attended each session. Sessions nobody attended are missing from the result.
   */
  @Query("select a.session.id as sessionId, count(distinct a.user.id) as participantCount"
      + " from MeetingAttendanceEntity a where a.session.id in :sessionIds group by a.session.id")
  List<SessionParticipantCount> countParticipants(@Param("sessionIds") Collection<Long> sessionIds);

  interface SessionParticipantCount {
    Long getSessionId();

    Integer getParticipantCount();
  }
}
