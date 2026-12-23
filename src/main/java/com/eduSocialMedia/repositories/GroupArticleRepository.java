package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.GroupArticleRepositoryCustom;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;

public interface GroupArticleRepository extends JpaRepository<GroupArticleEntity, Long>, JpaSpecificationExecutor<GroupArticleEntity>, GroupArticleRepositoryCustom {
  Optional<GroupArticleEntity> findBySlug(String slug);

  Optional<GroupArticleEntity> findByNameAndIsDeletedFalse(String name);

  Optional<GroupArticleEntity> findByIdAndIsDeletedFalse(Long id);

  /** Neither hidden nor deleted, and in a group that is neither. */
  @Query("select e from GroupArticleEntity e where e.id = :id and e.isDeleted = false and e.isActive = true"
      + " and e.group.isDeleted = false and e.group.isActive = true")
  Optional<GroupArticleEntity> findVisibleById(@Param("id") Long id);

  /** Deleted ones too. */
  @Query("select e from GroupArticleEntity e join fetch e.group left join fetch e.author where e.id in :ids")
  List<GroupArticleEntity> findAllWithGroupAndAuthorByIds(@Param("ids") Collection<Long> ids);

  // Every response names them
  @Override
  @EntityGraph(attributePaths = { "group", "author" })
  Page<GroupArticleEntity> findAll(Specification<GroupArticleEntity> spec, Pageable pageable);

  long countByGroupIdAndIsDeletedFalse(Long groupId);
}
