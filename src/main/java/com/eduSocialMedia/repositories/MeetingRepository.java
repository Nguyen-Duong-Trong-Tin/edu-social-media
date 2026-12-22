package com.eduSocialMedia.repositories;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.eduSocialMedia.repositories.customs.MeetingRepositoryCustom;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

public interface MeetingRepository extends JpaRepository<MeetingEntity, Long>, JpaSpecificationExecutor<MeetingEntity>,
    MeetingRepositoryCustom {
  // Host and group are fetched because every response shows them
  @Override
  @EntityGraph(attributePaths = { "host", "group" })
  Page<MeetingEntity> findAll(Specification<MeetingEntity> spec, Pageable pageable);

  @EntityGraph(attributePaths = { "host", "group" })
  Optional<MeetingEntity> findByCodeAndIsDeletedFalse(String code);

  Optional<MeetingEntity> findByIdAndIsDeletedFalse(Long id);

  boolean existsByCode(String code);
}
