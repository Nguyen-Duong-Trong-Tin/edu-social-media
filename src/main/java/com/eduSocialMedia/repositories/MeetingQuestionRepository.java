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

import com.eduSocialMedia.repositories.entities.MeetingQuestionEntity;

public interface MeetingQuestionRepository extends JpaRepository<MeetingQuestionEntity, Long> {
  @EntityGraph(attributePaths = { "user" })
  List<MeetingQuestionEntity> findAllBySessionIdOrderByIdAsc(Long sessionId);

  @EntityGraph(attributePaths = { "user" })
  Optional<MeetingQuestionEntity> findByIdAndSessionId(Long id, Long sessionId);

  // One column each: two hosts may change both at the same moment
  @Transactional
  @Modifying
  @Query("update MeetingQuestionEntity q set q.isAnswered = :value, q.updatedAt = current_timestamp where q.id = :id")
  void setAnswered(@Param("id") Long id, @Param("value") boolean value);

  @Transactional
  @Modifying
  @Query("update MeetingQuestionEntity q set q.isHidden = :value, q.updatedAt = current_timestamp where q.id = :id")
  void setHidden(@Param("id") Long id, @Param("value") boolean value);

  /**
   * The database deletes its upvotes too.
   */
  @Transactional
  @Modifying
  @Query("delete from MeetingQuestionEntity q where q.id = :id")
  void deleteQuestion(@Param("id") Long id);

  /**
   * Returns 0 when the user had not upvoted it.
   */
  @Transactional
  @Modifying
  @Query(value = "delete from meeting_question_upvotes where question_id = :id and user_id = :userId",
      nativeQuery = true)
  int removeUpvote(@Param("id") Long id, @Param("userId") Long userId);

  @Transactional
  @Modifying
  @Query(value = "insert into meeting_question_upvotes (question_id, user_id, created_at, updated_at)"
      + " select q.id, :userId, :now, :now from meeting_questions q where q.id = :id"
      + " on conflict (question_id, user_id) do nothing", nativeQuery = true)
  void addUpvote(@Param("id") Long id, @Param("userId") Long userId, @Param("now") LocalDateTime now);

  /**
   * Questions without any upvote are missing from the result.
   */
  @Query(value = "select u.question_id as questionId, count(*) as upvoteCount from meeting_question_upvotes u"
      + " where u.question_id in (:ids) group by u.question_id", nativeQuery = true)
  List<QuestionUpvotes> countUpvotes(@Param("ids") Collection<Long> ids);

  @Query(value = "select u.question_id from meeting_question_upvotes u where u.question_id in (:ids)"
      + " and u.user_id = :userId", nativeQuery = true)
  Set<Long> findUpvotedIds(@Param("ids") Collection<Long> ids, @Param("userId") Long userId);

  interface QuestionUpvotes {
    Long getQuestionId();

    Integer getUpvoteCount();
  }
}
