package com.eduSocialMedia.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;

import jakarta.persistence.LockModeType;

public interface MeetingAdmissionRepository extends JpaRepository<MeetingAdmissionEntity, Long> {
  Optional<MeetingAdmissionEntity> findBySessionIdAndUserId(Long sessionId, Long userId);

  @EntityGraph(attributePaths = "user")
  List<MeetingAdmissionEntity> findAllBySessionIdAndStatusOrderByRequestedAtAscIdAsc(Long sessionId,
      MeetingAdmissionStatusEnum status);

  /**
   * Locks the row until the transaction ends: the user may ask or cancel while a host approves or denies.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from MeetingAdmissionEntity a where a.session.id = :sessionId and a.user.id = :userId")
  Optional<MeetingAdmissionEntity> lockBySessionIdAndUserId(@Param("sessionId") Long sessionId,
      @Param("userId") Long userId);

  /**
   * Oldest request first, locked like lockBySessionIdAndUserId.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from MeetingAdmissionEntity a where a.session.id = :sessionId and a.status = :status"
      + " order by a.requestedAt, a.id")
  List<MeetingAdmissionEntity> lockAllBySessionIdAndStatus(@Param("sessionId") Long sessionId,
      @Param("status") MeetingAdmissionStatusEnum status);
}
