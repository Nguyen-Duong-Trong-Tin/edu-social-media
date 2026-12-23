package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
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

  long countByCreatedAtGreaterThanEqual(LocalDateTime from);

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

  /**
   * People the user may know, best first: 3 points for each mutual friend and 1 for each common group. When there are
   * not enough, the newest users follow with zero points. Leaves out friends, pending requests, blocks in either
   * direction, dismissed suggestions, and inactive users.
   */
  @Query(value = """
      with excluded as (
        select cast(:me as bigint) as user_id
        union select friend_id from friendships where user_id = :me
        union select receiver_id from friend_requests where sender_id = :me and status = 'PENDING'
        union select sender_id from friend_requests where receiver_id = :me and status = 'PENDING'
        union select blocked_id from user_blocks where blocker_id = :me
        union select blocker_id from user_blocks where blocked_id = :me
        union select dismissed_user_id from friend_suggestion_dismissals where user_id = :me
      ), fof as (
        select f2.friend_id as user_id, count(*) as mutual_count
        from friendships f1
        join users via on via.id = f1.friend_id and via.is_active and not via.is_deleted
        join friendships f2 on f2.user_id = f1.friend_id
        where f1.user_id = :me
        group by f2.friend_id
      ), same_group as (
        select other.user_id, count(*) as group_count
        from group_members mine
        join groups g on g.id = mine.group_id and not g.is_deleted
        join group_members other on other.group_id = mine.group_id and other.status = 'APPROVED'
        where mine.user_id = :me and mine.status = 'APPROVED'
        group by other.user_id
      ), scored as (
        select user_id, coalesce(mutual_count, 0) as mutual_count, coalesce(group_count, 0) as group_count
        from fof full join same_group using (user_id)
      ), known as (
        select s.user_id, s.mutual_count, s.group_count, s.mutual_count * 3 + s.group_count as score
        from scored s join users u on u.id = s.user_id and u.is_active and not u.is_deleted
        where s.user_id not in (select user_id from excluded)
        order by score desc, s.user_id desc
        limit :limit
      ), newest as (
        select u.id as user_id, 0 as mutual_count, 0 as group_count, 0 as score
        from users u
        where u.is_active and not u.is_deleted and u.id not in (select user_id from excluded)
          and u.id not in (select user_id from known)
        order by u.id desc
        limit :limit
      )
      select user_id as userId, mutual_count as mutualCount, group_count as groupCount
      from (select * from known union all select * from newest) suggestions
      order by score desc, user_id desc
      limit :limit
      """, nativeQuery = true)
  List<Suggestion> findSuggestions(@Param("me") Long me, @Param("limit") int limit);

  /**
   * For each of the others, the first friends by name that they have in common with me.
   */
  @Query(value = """
      select other_id as otherId, id, full_name as fullName, slug, avatar
      from (
        select f2.user_id as other_id, u.id, u.full_name, u.slug, u.avatar,
          row_number() over (partition by f2.user_id order by u.full_name, u.id) as position
        from friendships f1
        join friendships f2 on f2.friend_id = f1.friend_id
        join users u on u.id = f1.friend_id
        where f1.user_id = :me and f2.user_id in (:others) and u.is_active and not u.is_deleted
      ) mutual
      where position <= :perUser
      order by other_id, position
      """, nativeQuery = true)
  List<MutualFriend> previewMutualFriends(@Param("me") Long me, @Param("others") Collection<Long> others,
      @Param("perUser") int perUser);

  interface Suggestion {
    Long getUserId();

    Long getMutualCount();

    Long getGroupCount();
  }

  interface MutualFriend {
    Long getOtherId();

    Long getId();

    String getFullName();

    String getSlug();

    String getAvatar();
  }

  interface UserCount {
    Long getUserId();

    Long getTotal();
  }
}
