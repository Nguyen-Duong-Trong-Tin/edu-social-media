package com.eduSocialMedia.utils;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.RelationshipStatusEnum;
import com.eduSocialMedia.repositories.FriendRequestRepository;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.FriendshipRepository.UserCount;
import com.eduSocialMedia.repositories.UserBlockRepository;
import com.eduSocialMedia.repositories.entities.FriendshipEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Friends, blocks and mutual friends between users.
 */
@Component
public class FriendshipUtil {
  private final FriendshipRepository friendshipRepository;
  private final FriendRequestRepository friendRequestRepository;
  private final UserBlockRepository userBlockRepository;

  public FriendshipUtil(FriendshipRepository friendshipRepository, FriendRequestRepository friendRequestRepository,
      UserBlockRepository userBlockRepository) {
    this.friendshipRepository = friendshipRepository;
    this.friendRequestRepository = friendRequestRepository;
    this.userBlockRepository = userBlockRepository;
  }

  public boolean areFriends(Long a, Long b) {
    return this.friendshipRepository.existsByUserIdAndFriendId(a, b);
  }

  /** Whether a blocked b or b blocked a. */
  public boolean isBlockedEitherWay(Long a, Long b) {
    return this.userBlockRepository.existsBetween(a, b);
  }

  public boolean hasBlocked(Long blocker, Long blocked) {
    return this.userBlockRepository.existsByBlockerIdAndBlockedId(blocker, blocked);
  }

  /**
   * What other is to me. Does not tell that other blocked me: check hasBlocked(other, me) first.
   */
  public RelationshipStatusEnum statusOf(Long me, Long other) {
    if (me.equals(other)) {
      return RelationshipStatusEnum.SELF;
    }
    if (hasBlocked(me, other)) {
      return RelationshipStatusEnum.BLOCKED;
    }
    if (areFriends(me, other)) {
      return RelationshipStatusEnum.FRIENDS;
    }
    return this.friendRequestRepository.findPendingBetween(me, other)
        .map(request -> request.getSender().getId().equals(me) ? RelationshipStatusEnum.REQUEST_SENT
            : RelationshipStatusEnum.REQUEST_RECEIVED)
        .orElse(RelationshipStatusEnum.NONE);
  }

  /** Inactive and deleted friends are not counted, as in the list of mutual friends. */
  public long mutualFriendCount(Long a, Long b) {
    return mutualFriendCounts(a, List.of(b)).get(b);
  }

  /** Counts for a whole list in one query. Every id of others is in the result. */
  public Map<Long, Long> mutualFriendCounts(Long me, Collection<Long> others) {
    return others.isEmpty() ? Map.of()
        : withZeros(others, this.friendshipRepository.countMutualFriends(me, others));
  }

  /** Active friends of each user, in one query. Every id is in the result. */
  public Map<Long, Long> friendCounts(Collection<Long> userIds) {
    return userIds.isEmpty() ? Map.of()
        : withZeros(userIds, this.friendshipRepository.countActiveFriends(userIds));
  }

  /** Everyone I blocked or who blocked me. */
  public Set<Long> blockedEitherWayIds(Long me) {
    return new HashSet<>(this.userBlockRepository.findBlockedEitherWayIds(me));
  }

  /**
   * Writes both rows of the friendship, or those that are missing. Must be called inside the transaction of a service,
   * otherwise a failure could leave only one row.
   */
  public void createFriendship(UserEntity a, UserEntity b) {
    createRow(a, b);
    createRow(b, a);
  }

  /**
   * Deletes both rows of the friendship. Must be called inside the transaction of a service.
   */
  public void removeFriendship(Long a, Long b) {
    this.friendshipRepository.deleteByUserIdAndFriendId(a, b);
    this.friendshipRepository.deleteByUserIdAndFriendId(b, a);
  }

  private void createRow(UserEntity user, UserEntity friend) {
    if (!areFriends(user.getId(), friend.getId())) {
      this.friendshipRepository.save(FriendshipEntity.builder().user(user).friend(friend).build());
    }
  }

  private static Map<Long, Long> withZeros(Collection<Long> userIds, List<UserCount> counts) {
    Map<Long, Long> found = counts.stream().collect(Collectors.toMap(UserCount::getUserId, UserCount::getTotal));
    return userIds.stream().distinct().collect(Collectors.toMap(id -> id, id -> found.getOrDefault(id, 0L)));
  }
}
