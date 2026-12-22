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

import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;

public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipantEntity, Long> {
  Optional<MeetingParticipantEntity> findByMeetingIdAndUserId(Long meetingId, Long userId);

  List<MeetingParticipantEntity> findAllByMeetingId(Long meetingId);

  List<MeetingParticipantEntity> findAllByMeetingIdAndRole(Long meetingId, MeetingParticipantRoleEnum role);

  @EntityGraph(attributePaths = "user")
  List<MeetingParticipantEntity> findAllByMeetingIdAndRoleInOrderByIdAsc(Long meetingId,
      Collection<MeetingParticipantRoleEnum> roles);

  @EntityGraph(attributePaths = "user")
  List<MeetingParticipantEntity> findAllByMeetingIdAndUserIdInOrderByIdAsc(Long meetingId, Collection<Long> userIds);

  /**
   * Adds the user as INVITEE. Whoever already has a role in the meeting keeps it.
   */
  @Modifying
  @Query(value = "insert into meeting_participants (meeting_id, user_id, role, created_at, updated_at)"
      + " values (:meetingId, :userId, 'INVITEE', :now, :now) on conflict (meeting_id, user_id) do nothing",
      nativeQuery = true)
  int insertInviteeIfAbsent(@Param("meetingId") Long meetingId, @Param("userId") Long userId,
      @Param("now") LocalDateTime now);

  boolean existsByMeetingIdAndUserIdAndRoleIn(Long meetingId, Long userId,
      Collection<MeetingParticipantRoleEnum> roles);
}
