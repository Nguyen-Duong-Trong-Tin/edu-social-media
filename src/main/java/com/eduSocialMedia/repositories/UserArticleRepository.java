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

import com.eduSocialMedia.repositories.customs.UserArticleRepositoryCustom;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;

public interface UserArticleRepository extends JpaRepository<UserArticleEntity, Long>, JpaSpecificationExecutor<UserArticleEntity>, UserArticleRepositoryCustom {
  Optional<UserArticleEntity> findByIdAndIsDeletedFalse(Long id);

  long countByUserIdAndIsDeletedFalse(Long userId);

  /** Deleted ones too. */
  @Query("select e from UserArticleEntity e join fetch e.user where e.id in :ids")
  List<UserArticleEntity> findAllWithUserByIds(@Param("ids") Collection<Long> ids);

  // Every response names them
  @Override
  @EntityGraph(attributePaths = { "user" })
  Page<UserArticleEntity> findAll(Specification<UserArticleEntity> spec, Pageable pageable);
}
