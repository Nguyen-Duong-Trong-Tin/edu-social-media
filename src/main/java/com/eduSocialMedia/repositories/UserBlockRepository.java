package com.eduSocialMedia.repositories;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.UserBlockEntity;

public interface UserBlockRepository extends JpaRepository<UserBlockEntity, Long> {
  boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

  @Query("select count(b) > 0 from UserBlockEntity b where (b.blocker.id = :a and b.blocked.id = :b)"
      + " or (b.blocker.id = :b and b.blocked.id = :a)")
  boolean existsBetween(@Param("a") Long a, @Param("b") Long b);

  /**
   * Users that userId blocked, and users who blocked userId.
   */
  @Query("select case when b.blocker.id = :userId then b.blocked.id else b.blocker.id end from UserBlockEntity b"
      + " where b.blocker.id = :userId or b.blocked.id = :userId")
  List<Long> findBlockedEitherWayIds(@Param("userId") Long userId);

  @Modifying(flushAutomatically = true)
  @Query("delete from UserBlockEntity b where b.blocker.id = :blockerId and b.blocked.id = :blockedId")
  int deleteByBlockerIdAndBlockedId(@Param("blockerId") Long blockerId, @Param("blockedId") Long blockedId);

  /**
   * Whom blockerId blocked, newest first.
   */
  @Query(value = "select b from UserBlockEntity b join fetch b.blocked u where b.blocker.id = :blockerId"
      + " and u.isDeleted = false order by b.createdAt desc, b.id desc",
      countQuery = "select count(b) from UserBlockEntity b join b.blocked u where b.blocker.id = :blockerId"
          + " and u.isDeleted = false")
  Page<UserBlockEntity> findBlocked(@Param("blockerId") Long blockerId, Pageable pageable);
}
