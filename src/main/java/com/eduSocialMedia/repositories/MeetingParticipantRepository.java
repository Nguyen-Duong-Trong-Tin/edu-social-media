package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;

public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipantEntity, Long> {
  Optional<MeetingParticipantEntity> findByMeetingIdAndUserId(Long meetingId, Long userId);

  List<MeetingParticipantEntity> findAllByMeetingId(Long meetingId);

  List<MeetingParticipantEntity> findAllByMeetingIdAndRole(Long meetingId, MeetingParticipantRoleEnum role);

  boolean existsByMeetingIdAndUserIdAndRoleIn(Long meetingId, Long userId,
      Collection<MeetingParticipantRoleEnum> roles);
}
