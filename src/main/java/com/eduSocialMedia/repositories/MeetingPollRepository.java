package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.repositories.entities.MeetingPollEntity;

public interface MeetingPollRepository extends JpaRepository<MeetingPollEntity, Long> {
  @EntityGraph(attributePaths = { "options" })
  List<MeetingPollEntity> findAllBySessionIdOrderByIdAsc(Long sessionId);

  @EntityGraph(attributePaths = { "options" })
  Optional<MeetingPollEntity> findByIdAndSessionId(Long id, Long sessionId);

  /**
   * Votes, or changes the vote. Returns 0 when the poll is closed.
   */
  @Transactional
  @Modifying
  @Query(value = "insert into meeting_poll_votes (poll_id, option_id, user_id, created_at, updated_at)"
      + " select p.id, :optionId, :userId, :now, :now from meeting_polls p where p.id = :pollId and p.status = 'OPEN'"
      + " on conflict (poll_id, user_id) do update set option_id = excluded.option_id,"
      + " updated_at = excluded.updated_at", nativeQuery = true)
  int vote(@Param("pollId") Long pollId, @Param("optionId") Long optionId, @Param("userId") Long userId,
      @Param("now") LocalDateTime now);

  @Transactional
  @Modifying
  @Query("update MeetingPollEntity p set p.status = CLOSED, p.updatedAt = current_timestamp where p.id = :id")
  void close(@Param("id") Long id);

  /**
   * The database deletes its options and votes too.
   */
  @Transactional
  @Modifying
  @Query("delete from MeetingPollEntity p where p.id = :id")
  void deletePoll(@Param("id") Long id);

  /**
   * Options nobody chose are missing from the result.
   */
  @Query(value = "select v.poll_id as pollId, v.option_id as optionId, count(*) as voteCount"
      + " from meeting_poll_votes v where v.poll_id in (:pollIds) group by v.poll_id, v.option_id", nativeQuery = true)
  List<OptionVotes> countVotes(@Param("pollIds") Collection<Long> pollIds);

  @Query(value = "select v.option_id from meeting_poll_votes v where v.poll_id in (:pollIds) and v.user_id = :userId",
      nativeQuery = true)
  List<Long> findVotedOptionIds(@Param("pollIds") Collection<Long> pollIds, @Param("userId") Long userId);

  /**
   * Sessions without any poll are missing from the result.
   */
  @Query("select p.session.id as sessionId, count(p) as pollCount from MeetingPollEntity p"
      + " where p.session.id in :sessionIds group by p.session.id")
  List<SessionPollCount> countPolls(@Param("sessionIds") Collection<Long> sessionIds);

  interface OptionVotes {
    Long getPollId();

    Long getOptionId();

    Integer getVoteCount();
  }

  interface SessionPollCount {
    Long getSessionId();

    Integer getPollCount();
  }
}
