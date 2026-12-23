package com.eduSocialMedia.repositories;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.eduSocialMedia.repositories.customs.UserArticleRepositoryCustom;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;

public interface UserArticleRepository extends JpaRepository<UserArticleEntity, Long>, JpaSpecificationExecutor<UserArticleEntity>, UserArticleRepositoryCustom {
  Optional<UserArticleEntity> findByIdAndIsDeletedFalse(Long id);

  long countByUserIdAndIsDeletedFalse(Long userId);

  // Every response names them
  @Override
  @EntityGraph(attributePaths = { "user" })
  Page<UserArticleEntity> findAll(Specification<UserArticleEntity> spec, Pageable pageable);
}
