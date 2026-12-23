package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.UserRepositoryCustom;
import com.eduSocialMedia.repositories.entities.UserEntity;

import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<UserEntity, Long>, JpaSpecificationExecutor<UserEntity>, UserRepositoryCustom {
  Optional<UserEntity> findByEmail(String email);

  Optional<UserEntity> findByEmailAndIsDeletedFalse(String email);

  Optional<UserEntity> findByEmailAndIsDeletedFalseAndIsActiveTrue(String email);

  /**
   * The emails must be lower-cased. Also finds deleted and inactive users.
   */
  @Query("select u from UserEntity u where lower(u.email) in :emails")
  List<UserEntity> findAllByLowerCaseEmails(@Param("emails") Collection<String> emails);

  Optional<UserEntity> findBySlug(String slug);

  Optional<UserEntity> findBySlugAndIsDeletedFalseAndIsActiveTrue(String slug);

  Optional<UserEntity> findByIdAndIsDeletedFalse(Long id);

  Optional<UserEntity> findByIdAndIsDeletedFalseAndIsActiveTrue(Long id);

  @Query("select u.id from UserEntity u where u.id in :ids and u.isActive = true and u.isDeleted = false")
  List<Long> findActiveIds(@Param("ids") Collection<Long> ids);

  /**
   * Locks the users until the end of the transaction, always in the same order so that two callers cannot block each
   * other. Whoever changes the relationship of two users takes this lock first.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from UserEntity u where u.id in :ids order by u.id asc")
  List<UserEntity> lockAllByIds(@Param("ids") Collection<Long> ids);

  @Query("select u.id from UserEntity u where u.isActive = false and u.isDeleted = false and u.lockedUntil <= :now"
      + " order by u.id asc")
  List<Long> findIdsWithExpiredLock(@Param("now") LocalDateTime now);

  /**
   * 1 for the caller that unlocks the user, 0 when the lock goes on or somebody else ended it.
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update UserEntity u set u.isActive = true, u.lockedReason = null, u.lockedAt = null, u.lockedUntil = null,"
      + " u.lockedByAccountId = null where u.id = :id and u.isActive = false and u.isDeleted = false"
      + " and u.lockedUntil <= :now")
  int unlockExpired(@Param("id") Long id, @Param("now") LocalDateTime now);

  /** Locked ones too. For the pattern see QueryUtil.containsPattern. */
  @Query("select u from UserEntity u where u.isDeleted = false"
      + " and (u.fullName ilike :pattern escape '!' or u.email ilike :pattern escape '!')"
      + " order by u.fullName asc, u.id asc")
  List<UserEntity> searchForAdmin(@Param("pattern") String pattern, Limit limit);

  @Query("select count(u) from UserEntity u where u.isDeleted = false and u.isActive = false"
      + " and u.lockedUntil > :now and u.lockedUntil <= :until")
  long countLocksEnding(@Param("now") LocalDateTime now, @Param("until") LocalDateTime until);

  /**
   * Active, not deleted users other than excludedId whose full name matches namePattern (case-insensitive LIKE,
   * escaped with '!') or whose email equals email (already lower-cased), ordered by name. Leaves out whoever has a
   * block with excludedId, in either direction.
   */
  @Query("select u from UserEntity u where u.isDeleted = false and u.isActive = true and u.id <> :excludedId"
      + " and (u.fullName ilike :namePattern escape '!' or lower(u.email) = :email)"
      + " and not exists (select b.id from UserBlockEntity b where (b.blocker.id = :excludedId"
      + " and b.blocked.id = u.id) or (b.blocker.id = u.id and b.blocked.id = :excludedId))"
      + " order by u.fullName asc, u.id asc")
  List<UserEntity> searchActive(@Param("namePattern") String namePattern, @Param("email") String email,
      @Param("excludedId") Long excludedId, Limit limit);
}
