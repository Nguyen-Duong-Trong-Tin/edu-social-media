package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.repositories.entities.MeetingNotesEntity;

public interface MeetingNotesRepository extends JpaRepository<MeetingNotesEntity, Long> {
  @EntityGraph(attributePaths = { "session", "session.meeting", "session.meeting.host", "session.meeting.group" })
  Optional<MeetingNotesEntity> findBySessionId(Long sessionId);

  boolean existsBySessionId(Long sessionId);

  /**
   * Which of these sessions have notes, finished or not.
   */
  @Query("select n.session.id from MeetingNotesEntity n where n.session.id in :sessionIds")
  Set<Long> findSessionIds(@Param("sessionIds") Collection<Long> sessionIds);

  /**
   * Sessions that ended before that time and still wait for their notes.
   */
  @Query("select n.session.id from MeetingNotesEntity n where n.status = PENDING and n.session.endedAt < :endedBefore")
  List<Long> findDueSessionIds(@Param("endedBefore") LocalDateTime endedBefore);

  /**
   * Returns 1 for the only caller that may make the notes, 0 for the others.
   */
  @Transactional
  @Modifying
  @Query("update MeetingNotesEntity n set n.status = PROCESSING, n.updatedAt = current_timestamp"
      + " where n.id = :id and n.status = PENDING")
  int claim(@Param("id") Long id);

  /**
   * Asks for new notes. Returns 0 when they are already on their way.
   */
  @Transactional
  @Modifying
  @Query("update MeetingNotesEntity n set n.status = PENDING, n.error = null, n.updatedAt = current_timestamp"
      + " where n.id = :id and n.status in (READY, FAILED)")
  int restart(@Param("id") Long id);

  /**
   * Gives up on notes nobody works on any more, because the server stopped in the middle.
   */
  @Transactional
  @Modifying
  @Query("update MeetingNotesEntity n set n.status = FAILED, n.error = :error, n.updatedAt = current_timestamp"
      + " where n.status = PROCESSING and n.updatedAt < :updatedBefore")
  int failStuck(@Param("updatedBefore") LocalDateTime updatedBefore, @Param("error") String error);
}
