package com.eduSocialMedia.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.repositories.entities.MeetingAttendanceEntity;

public interface MeetingAttendanceRepository extends JpaRepository<MeetingAttendanceEntity, Long> {
  Optional<MeetingAttendanceEntity> findByParticipantSid(String participantSid);

  List<MeetingAttendanceEntity> findAllBySessionId(Long sessionId);

  List<MeetingAttendanceEntity> findAllBySessionIdAndLeftAtIsNull(Long sessionId);

  boolean existsBySessionIdAndUserId(Long sessionId, Long userId);
}
