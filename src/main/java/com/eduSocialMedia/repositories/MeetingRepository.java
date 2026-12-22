package com.eduSocialMedia.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.eduSocialMedia.repositories.customs.MeetingRepositoryCustom;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

public interface MeetingRepository extends JpaRepository<MeetingEntity, Long>, JpaSpecificationExecutor<MeetingEntity>,
    MeetingRepositoryCustom {
  Optional<MeetingEntity> findByCodeAndIsDeletedFalse(String code);

  Optional<MeetingEntity> findByIdAndIsDeletedFalse(Long id);

  boolean existsByCode(String code);
}
