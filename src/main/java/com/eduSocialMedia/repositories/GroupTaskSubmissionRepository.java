package com.eduSocialMedia.repositories;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.GroupTaskSubmissionRepositoryCustom;
import com.eduSocialMedia.repositories.entities.GroupTaskSubmissionEntity;

public interface GroupTaskSubmissionRepository extends JpaRepository<GroupTaskSubmissionEntity, Long>, JpaSpecificationExecutor<GroupTaskSubmissionEntity>, GroupTaskSubmissionRepositoryCustom {
  Optional<GroupTaskSubmissionEntity> findBySlug(String slug);

  Optional<GroupTaskSubmissionEntity> findByNameAndIsDeletedFalse(String name);

  Optional<GroupTaskSubmissionEntity> findByIdAndIsDeletedFalse(Long id);

  /** Not deleted, and of a task and group that are neither hidden nor deleted. */
  @Query("select s from GroupTaskSubmissionEntity s join s.groupTask t join t.group g where s.id = :id"
      + " and s.isDeleted = false and t.isDeleted = false and t.isActive = true and g.isDeleted = false"
      + " and g.isActive = true")
  Optional<GroupTaskSubmissionEntity> findVisibleById(@Param("id") Long id);

  boolean existsByGroupTaskIdAndUserIdAndIsDeletedFalse(Long groupTaskId, Long userId);

  long countByUserIdAndIsDeletedFalse(Long userId);

  // Every response names them
  @Override
  @EntityGraph(attributePaths = { "user", "groupTask" })
  Page<GroupTaskSubmissionEntity> findAll(Specification<GroupTaskSubmissionEntity> spec, Pageable pageable);
}
