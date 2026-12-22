package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.SocialErrorCode;
import com.eduSocialMedia.converters.UserConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friends.FriendResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.FriendshipEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RelationshipService;
import com.eduSocialMedia.services.client.ClientFriendService;
import com.eduSocialMedia.utils.FriendshipUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class ClientFriendServiceImpl implements ClientFriendService {
  private static final int MAX_RELATIONSHIPS = 50;

  private final FriendshipRepository friendshipRepository;
  private final UserRepository userRepository;
  private final UserConverter userConverter;
  private final FriendshipUtil friendshipUtil;
  private final RelationshipService relationshipService;

  ClientFriendServiceImpl(FriendshipRepository friendshipRepository, UserRepository userRepository,
      UserConverter userConverter, FriendshipUtil friendshipUtil, RelationshipService relationshipService) {
    this.friendshipRepository = friendshipRepository;
    this.userRepository = userRepository;
    this.userConverter = userConverter;
    this.friendshipUtil = friendshipUtil;
    this.relationshipService = relationshipService;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<FriendResponseDto>>> find(Long userId, String keyword,
      Pageable pageable, UserEntity me) {
    Long ownerId = userId == null ? me.getId() : userId;
    if (!isReachable(ownerId, me)) {
      return userNotFound();
    }

    Page<FriendshipEntity> page = this.friendshipRepository.findFriends(ownerId, me.getId(),
        QueryUtil.containsPattern(keyword), QueryUtil.unsorted(pageable));
    Map<Long, Long> mutualCounts = this.friendshipUtil.mutualFriendCounts(me.getId(),
        page.getContent().stream().map(friendship -> friendship.getFriend().getId()).toList());
    return ResponseDto.success(ResponseSpecification.of(page, page.getContent().stream()
        .map(friendship -> FriendResponseDto.builder()
            .user(this.userConverter.toUserBriefResponseDto(friendship.getFriend()))
            // Someone's list of friends can contain me
            .mutualFriendCount(friendship.getFriend().getId().equals(me.getId()) ? 0L
                : mutualCounts.get(friendship.getFriend().getId()))
            .friendsSince(friendship.getCreatedAt())
            .build())
        .toList()));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> unfriend(Long userId, UserEntity me) {
    this.userRepository.lockAllByIds(List.of(me.getId(), userId));
    if (!this.friendshipUtil.areFriends(me.getId(), userId)) {
      return ResponseDto.conflict(List.of(SocialErrorCode.NOT_FRIENDS));
    }
    this.friendshipUtil.removeFriendship(me.getId(), userId);
    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<UserBriefResponseDto>>> findMutual(Long userId,
      Pageable pageable, UserEntity me) {
    if (!isReachable(userId, me)) {
      return userNotFound();
    }
    Page<UserEntity> page = this.friendshipRepository.findMutualFriends(me.getId(), userId,
        QueryUtil.unsorted(pageable));
    return ResponseDto.success(ResponseSpecification.of(page,
        page.getContent().stream().map(this.userConverter::toUserBriefResponseDto).toList()));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<RelationshipResponseDto>> getRelationship(Long userId, UserEntity me) {
    // Whoever I blocked is still shown to me, so that I can unblock them
    if (this.userRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(userId).isEmpty()
        || this.friendshipUtil.hasBlocked(userId, me.getId())) {
      return userNotFound();
    }
    return ResponseDto.success(this.relationshipService.get(me.getId(), userId));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<RelationshipResponseDto>>> getRelationships(List<Long> userIds,
      UserEntity me) {
    if (userIds.size() > MAX_RELATIONSHIPS) {
      return ResponseDto.badRequest(List.of("At most " + MAX_RELATIONSHIPS + " users at a time"));
    }
    return ResponseDto.success(this.relationshipService.getAll(me.getId(), userIds));
  }

  private boolean isReachable(Long userId, UserEntity me) {
    return userId.equals(me.getId())
        || this.userRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(userId).isPresent()
            && !this.friendshipUtil.isBlockedEitherWay(me.getId(), userId);
  }

  private static <T> ResponseEntity<ResponseDto<T>> userNotFound() {
    return ResponseDto.notFound("User not found");
  }
}
