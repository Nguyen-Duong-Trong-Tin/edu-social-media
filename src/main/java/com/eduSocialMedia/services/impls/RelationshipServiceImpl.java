package com.eduSocialMedia.services.impls;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.enums.RelationshipStatusEnum;
import com.eduSocialMedia.repositories.FriendRequestRepository;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.FriendRequestEntity;
import com.eduSocialMedia.services.RelationshipService;
import com.eduSocialMedia.utils.FriendshipUtil;

@Service
public class RelationshipServiceImpl implements RelationshipService {
  private final UserRepository userRepository;
  private final FriendshipRepository friendshipRepository;
  private final FriendRequestRepository friendRequestRepository;
  private final FriendshipUtil friendshipUtil;

  RelationshipServiceImpl(UserRepository userRepository, FriendshipRepository friendshipRepository,
      FriendRequestRepository friendRequestRepository, FriendshipUtil friendshipUtil) {
    this.userRepository = userRepository;
    this.friendshipRepository = friendshipRepository;
    this.friendRequestRepository = friendRequestRepository;
    this.friendshipUtil = friendshipUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public RelationshipResponseDto get(Long me, Long other) {
    RelationshipStatusEnum status = this.friendshipUtil.statusOf(me, other);
    if (status == RelationshipStatusEnum.BLOCKED) {
      return RelationshipResponseDto.builder().userId(other).status(status).mutualFriendCount(0L).friendCount(0L)
          .build();
    }
    boolean pending = status == RelationshipStatusEnum.REQUEST_SENT
        || status == RelationshipStatusEnum.REQUEST_RECEIVED;
    return RelationshipResponseDto.builder()
        .userId(other)
        .status(status)
        .requestId(pending ? this.friendRequestRepository.findPendingBetween(me, other)
            .map(FriendRequestEntity::getId).orElse(null) : null)
        .mutualFriendCount(status == RelationshipStatusEnum.SELF ? 0L
            : this.friendshipUtil.mutualFriendCount(me, other))
        .friendCount(this.friendshipUtil.friendCounts(List.of(other)).get(other))
        .build();
  }

  @Override
  @Transactional(readOnly = true)
  public List<RelationshipResponseDto> getAll(Long me, Collection<Long> others) {
    if (others.isEmpty()) {
      return List.of();
    }
    Set<Long> ids = new LinkedHashSet<>(others);
    ids.retainAll(this.userRepository.findActiveIds(ids));
    ids.removeAll(this.friendshipUtil.blockedEitherWayIds(me));
    if (ids.isEmpty()) {
      return List.of();
    }

    Set<Long> friendIds = new HashSet<>(this.friendshipRepository.findFriendIdsIn(me, ids));
    Map<Long, FriendRequestEntity> requests = this.friendRequestRepository.findPendingWith(me, ids).stream()
        .collect(Collectors.toMap(request -> request.getSender().getId().equals(me) ? request.getReceiver().getId()
            : request.getSender().getId(), Function.identity()));
    Map<Long, Long> mutualCounts = this.friendshipUtil.mutualFriendCounts(me, ids);
    Map<Long, Long> friendCounts = this.friendshipUtil.friendCounts(ids);

    return ids.stream().map(id -> {
      FriendRequestEntity request = requests.get(id);
      RelationshipStatusEnum status;
      if (id.equals(me)) {
        status = RelationshipStatusEnum.SELF;
      } else if (friendIds.contains(id)) {
        status = RelationshipStatusEnum.FRIENDS;
      } else if (request == null) {
        status = RelationshipStatusEnum.NONE;
      } else {
        status = request.getSender().getId().equals(me) ? RelationshipStatusEnum.REQUEST_SENT
            : RelationshipStatusEnum.REQUEST_RECEIVED;
      }
      return RelationshipResponseDto.builder()
          .userId(id)
          .status(status)
          .requestId(request == null ? null : request.getId())
          .mutualFriendCount(status == RelationshipStatusEnum.SELF ? 0L : mutualCounts.get(id))
          .friendCount(friendCounts.get(id))
          .build();
    }).toList();
  }
}
