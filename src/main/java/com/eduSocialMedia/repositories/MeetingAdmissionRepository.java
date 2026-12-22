package com.eduSocialMedia.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;

public interface MeetingAdmissionRepository extends JpaRepository<MeetingAdmissionEntity, Long> {
  Optional<MeetingAdmissionEntity> findBySessionIdAndUserId(Long sessionId, Long userId);

  List<MeetingAdmissionEntity> findAllBySessionIdAndStatus(Long sessionId, MeetingAdmissionStatusEnum status);
}
