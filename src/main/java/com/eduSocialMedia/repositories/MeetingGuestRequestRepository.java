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

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.repositories.entities.MeetingGuestRequestEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface MeetingGuestRequestRepository extends JpaRepository<MeetingGuestRequestEntity, Long> {
  @EntityGraph(attributePaths = { "session", "session.meeting", "session.meeting.host", "session.meeting.group" })
  Optional<MeetingGuestRequestEntity> findByGuestKey(String guestKey);

  Optional<MeetingGuestRequestEntity> findByIdAndSessionId(Long id, Long sessionId);

  List<MeetingGuestRequestEntity> findAllBySessionIdAndStatusOrderByIdAsc(Long sessionId,
      MeetingAdmissionStatusEnum status);

  boolean existsByIdAndStatus(Long id, MeetingAdmissionStatusEnum status);

  /**
   * Returns 0 when the request does not have the expected status any more, e.g. because another host was faster.
   */
  @Transactional
  @Modifying
  @Query("update MeetingGuestRequestEntity r set r.status = :status, r.resolvedAt = :now, r.resolvedBy = :resolvedBy,"
      + " r.updatedAt = current_timestamp where r.id = :id and r.status = :expected")
  int resolve(@Param("id") Long id, @Param("expected") MeetingAdmissionStatusEnum expected,
      @Param("status") MeetingAdmissionStatusEnum status, @Param("resolvedBy") UserEntity resolvedBy,
      @Param("now") LocalDateTime now);

  @Transactional
  @Modifying
  @Query("delete from MeetingGuestRequestEntity r where r.id = :id and r.status = :status")
  int deleteByIdAndStatus(@Param("id") Long id, @Param("status") MeetingAdmissionStatusEnum status);
}
