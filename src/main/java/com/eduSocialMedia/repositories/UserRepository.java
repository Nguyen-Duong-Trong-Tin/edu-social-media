package com.eduSocialMedia.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.UserRepositoryCustom;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface UserRepository extends JpaRepository<UserEntity, Long>, JpaSpecificationExecutor<UserEntity>, UserRepositoryCustom {
  Optional<UserEntity> findByEmail(String email);

  Optional<UserEntity> findByEmailAndIsDeletedFalseAndIsActiveTrue(String email);

  Optional<UserEntity> findBySlug(String slug);

  Optional<UserEntity> findByIdAndIsDeletedFalse(Long id);

  /**
   * Active, not deleted users other than excludedId whose full name matches namePattern (case-insensitive LIKE,
   * escaped with '!') or whose email equals email (already lower-cased), ordered by name.
   */
  @Query("select u from UserEntity u where u.isDeleted = false and u.isActive = true and u.id <> :excludedId"
      + " and (u.fullName ilike :namePattern escape '!' or lower(u.email) = :email)"
      + " order by u.fullName asc, u.id asc")
  List<UserEntity> searchActive(@Param("namePattern") String namePattern, @Param("email") String email,
      @Param("excludedId") Long excludedId, Limit limit);
}
