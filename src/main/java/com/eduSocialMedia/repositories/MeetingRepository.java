package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.MeetingRepositoryCustom;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

import jakarta.persistence.LockModeType;

public interface MeetingRepository extends JpaRepository<MeetingEntity, Long>, JpaSpecificationExecutor<MeetingEntity>,
    MeetingRepositoryCustom {
  // Host and group are fetched because every response shows them
  @Override
  @EntityGraph(attributePaths = { "host", "group" })
  Page<MeetingEntity> findAll(Specification<MeetingEntity> spec, Pageable pageable);

  @EntityGraph(attributePaths = { "host", "group" })
  Optional<MeetingEntity> findByCodeAndIsDeletedFalse(String code);

  @EntityGraph(attributePaths = { "host", "group" })
  Optional<MeetingEntity> findByIdAndIsDeletedFalse(Long id);

  /**
   * Locks the row until the transaction ends: two hosts may change different settings at the same time.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select m from MeetingEntity m where m.id = :id and m.isDeleted = false")
  Optional<MeetingEntity> lockById(@Param("id") Long id);

  boolean existsByCode(String code);

  @EntityGraph(attributePaths = { "host", "group" })
  List<MeetingEntity> findAllByIsDeletedFalseAndReminderSentAtIsNullAndScheduledStartAtBetween(LocalDateTime from,
      LocalDateTime to);

  /**
   * 1 for the caller that gets to send the reminder, 0 when it was already sent.
   */
  @Modifying
  @Query("update MeetingEntity m set m.reminderSentAt = :now where m.id = :id and m.reminderSentAt is null")
  int markReminderSent(@Param("id") Long id, @Param("now") LocalDateTime now);

  /** For the pattern see QueryUtil.containsPattern. */
  @Query("select m from MeetingEntity m where m.isDeleted = false"
      + " and (m.title ilike :pattern escape '!' or m.code ilike :pattern escape '!') order by m.id desc")
  List<MeetingEntity> searchForAdmin(@Param("pattern") String pattern, Limit limit);

  long countByHostIdAndIsDeletedFalse(Long hostId);

  long countByGroupIdAndIsDeletedFalse(Long groupId);
}
