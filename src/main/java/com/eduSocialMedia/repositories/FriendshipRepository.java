package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.FriendshipEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface FriendshipRepository extends JpaRepository<FriendshipEntity, Long> {
  boolean existsByUserIdAndFriendId(Long userId, Long friendId);

  long countByUserId(Long userId);

  @Modifying(flushAutomatically = true)
  @Query("delete from FriendshipEntity f where f.user.id = :userId and f.friend.id = :friendId")
  int deleteByUserIdAndFriendId(@Param("userId") Long userId, @Param("friendId") Long friendId);

  /**
   * Active friends of userId that viewerId may see (no block in either direction), ordered by name. namePattern is a
   * case-insensitive LIKE, escaped with '!'.
   */
  @Query(value = "select f from FriendshipEntity f join fetch f.friend u where f.user.id = :userId"
      + " and u.isActive = true and u.isDeleted = false and u.fullName ilike :namePattern escape '!'"
      + " and not exists (select b.id from UserBlockEntity b where (b.blocker.id = :viewerId and b.blocked.id = u.id)"
      + " or (b.blocker.id = u.id and b.blocked.id = :viewerId)) order by u.fullName asc, u.id asc",
      countQuery = "select count(f) from FriendshipEntity f join f.friend u where f.user.id = :userId"
          + " and u.isActive = true and u.isDeleted = false and u.fullName ilike :namePattern escape '!'"
          + " and not exists (select b.id from UserBlockEntity b where (b.blocker.id = :viewerId"
          + " and b.blocked.id = u.id) or (b.blocker.id = u.id and b.blocked.id = :viewerId))")
  Page<FriendshipEntity> findFriends(@Param("userId") Long userId, @Param("viewerId") Long viewerId,
      @Param("namePattern") String namePattern, Pageable pageable);

  /**
   * Active friends that a and b have in common, ordered by name.
   */
  @Query(value = "select u from FriendshipEntity f join f.friend u where f.user.id = :a and u.isActive = true"
      + " and u.isDeleted = false and exists (select f2.id from FriendshipEntity f2 where f2.user.id = :b"
      + " and f2.friend.id = u.id) order by u.fullName asc, u.id asc",
      countQuery = "select count(u) from FriendshipEntity f join f.friend u where f.user.id = :a and u.isActive = true"
          + " and u.isDeleted = false and exists (select f2.id from FriendshipEntity f2 where f2.user.id = :b"
          + " and f2.friend.id = u.id)")
  Page<UserEntity> findMutualFriends(@Param("a") Long a, @Param("b") Long b, Pageable pageable);

  /**
   * Active friends that me has in common with each of the others. Those without any are missing from the result.
   */
  @Query(value = "select f2.user_id as userId, count(*) as total from friendships f1"
      + " join friendships f2 on f2.friend_id = f1.friend_id join users u on u.id = f1.friend_id"
      + " where f1.user_id = :me and f2.user_id in (:others) and u.is_active and not u.is_deleted"
      + " group by f2.user_id", nativeQuery = true)
  List<UserCount> countMutualFriends(@Param("me") Long me, @Param("others") Collection<Long> others);

  /**
   * Active friends of each user. Those without any are missing from the result.
   */
  @Query("select f.user.id as userId, count(f) as total from FriendshipEntity f join f.friend u"
      + " where f.user.id in :userIds and u.isActive = true and u.isDeleted = false group by f.user.id")
  List<UserCount> countActiveFriends(@Param("userIds") Collection<Long> userIds);

  @Query("select f.friend.id from FriendshipEntity f where f.user.id = :userId and f.friend.id in :friendIds")
  List<Long> findFriendIdsIn(@Param("userId") Long userId, @Param("friendIds") Collection<Long> friendIds);

  interface UserCount {
    Long getUserId();

    Long getTotal();
  }
}
