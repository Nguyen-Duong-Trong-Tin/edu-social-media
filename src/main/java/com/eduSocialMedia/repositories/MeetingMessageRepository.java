package com.eduSocialMedia.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.repositories.entities.MeetingMessageEntity;

public interface MeetingMessageRepository extends JpaRepository<MeetingMessageEntity, Long> {
  @EntityGraph(attributePaths = { "session", "user" })
  List<MeetingMessageEntity> findAllBySessionIdAndIsDeletedFalseOrderByCreatedAtDescIdDesc(Long sessionId,
      Limit limit);

  /**
   * Deleted messages included.
   */
  @EntityGraph(attributePaths = { "session", "user" })
  List<MeetingMessageEntity> findAllBySessionIdOrderByCreatedAtAscIdAsc(Long sessionId);

  @EntityGraph(attributePaths = { "session", "user" })
  Optional<MeetingMessageEntity> findByIdAndMeetingIdAndIsDeletedFalse(Long id, Long meetingId);
}
