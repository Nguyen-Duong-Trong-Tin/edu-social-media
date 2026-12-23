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

import com.eduSocialMedia.repositories.customs.GroupTaskRepositoryCustom;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;

public interface GroupTaskRepository extends JpaRepository<GroupTaskEntity, Long>, JpaSpecificationExecutor<GroupTaskEntity>, GroupTaskRepositoryCustom {
  Optional<GroupTaskEntity> findBySlug(String slug);

  Optional<GroupTaskEntity> findByNameAndIsDeletedFalse(String name);

  Optional<GroupTaskEntity> findByIdAndIsDeletedFalse(Long id);

  /** Neither hidden nor deleted, and in a group that is neither. */
  @Query("select e from GroupTaskEntity e where e.id = :id and e.isDeleted = false and e.isActive = true"
      + " and e.group.isDeleted = false and e.group.isActive = true")
  Optional<GroupTaskEntity> findVisibleById(@Param("id") Long id);

  // Every response names them
  @Override
  @EntityGraph(attributePaths = { "group", "createdBy" })
  Page<GroupTaskEntity> findAll(Specification<GroupTaskEntity> spec, Pageable pageable);

  long countByGroupIdAndIsDeletedFalse(Long groupId);
}
