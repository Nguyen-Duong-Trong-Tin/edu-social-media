package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.MeetingTranscriptSegmentEntity;

public interface MeetingTranscriptSegmentRepository extends JpaRepository<MeetingTranscriptSegmentEntity, Long> {
  @EntityGraph(attributePaths = { "user" })
  List<MeetingTranscriptSegmentEntity> findAllBySessionIdOrderBySpokenAtAscIdAsc(Long sessionId);

  /**
   * Which of these sessions have a transcript.
   */
  @Query("select distinct s.session.id from MeetingTranscriptSegmentEntity s where s.session.id in :sessionIds")
  Set<Long> findSessionIds(@Param("sessionIds") Collection<Long> sessionIds);
}
