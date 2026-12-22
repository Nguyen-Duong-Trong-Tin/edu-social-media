package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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
import com.eduSocialMedia.dtos.friends.FriendSuggestionResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.enums.FriendSuggestionReasonEnum;
import com.eduSocialMedia.repositories.FriendSuggestionDismissalRepository;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.FriendshipRepository.MutualFriend;
import com.eduSocialMedia.repositories.FriendshipRepository.Suggestion;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.FriendshipEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RelationshipService;
import com.eduSocialMedia.services.client.ClientFriendService;
import com.eduSocialMedia.utils.FriendshipUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class ClientFriendServiceImpl implements ClientFriendService {
  private static final int MAX_RELATIONSHIPS = 50;
  private static final int SUGGESTIONS_DEFAULT_LIMIT = 20;
  private static final int SUGGESTIONS_MAX_LIMIT = 50;
  private static final int MUTUAL_FRIENDS_PREVIEW = 3;

  private final FriendshipRepository friendshipRepository;
  private final FriendSuggestionDismissalRepository dismissalRepository;
  private final UserRepository userRepository;
  private final UserConverter userConverter;
  private final FriendshipUtil friendshipUtil;
  private final RelationshipService relationshipService;
  private final MeetingTimeUtil meetingTimeUtil;

  ClientFriendServiceImpl(FriendshipRepository friendshipRepository,
      FriendSuggestionDismissalRepository dismissalRepository, UserRepository userRepository,
      UserConverter userConverter, FriendshipUtil friendshipUtil, RelationshipService relationshipService,
      MeetingTimeUtil meetingTimeUtil) {
    this.friendshipRepository = friendshipRepository;
    this.dismissalRepository = dismissalRepository;
    this.userRepository = userRepository;
    this.userConverter = userConverter;
    this.friendshipUtil = friendshipUtil;
    this.relationshipService = relationshipService;
    this.meetingTimeUtil = meetingTimeUtil;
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

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<FriendSuggestionResponseDto>>> findSuggestions(Integer limit,
      UserEntity me) {
    int size = limit == null ? SUGGESTIONS_DEFAULT_LIMIT : Math.clamp(limit, 1, SUGGESTIONS_MAX_LIMIT);
    List<Suggestion> suggestions = this.friendshipRepository.findSuggestions(me.getId(), size);
    if (suggestions.isEmpty()) {
      return ResponseDto.success(List.of());
    }

    List<Long> ids = suggestions.stream().map(Suggestion::getUserId).toList();
    Map<Long, UserEntity> users = this.userRepository.findAllById(ids).stream()
        .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
    Map<Long, List<UserBriefResponseDto>> previews = this.friendshipRepository
        .previewMutualFriends(me.getId(), ids, MUTUAL_FRIENDS_PREVIEW).stream()
        .collect(Collectors.groupingBy(MutualFriend::getOtherId, Collectors.mapping(
            friend -> new UserBriefResponseDto(friend.getId(), friend.getFullName(), friend.getSlug(),
                friend.getAvatar()),
            Collectors.toList())));
    return ResponseDto.success(suggestions.stream()
        .map(suggestion -> FriendSuggestionResponseDto.builder()
            .user(this.userConverter.toUserBriefResponseDto(users.get(suggestion.getUserId())))
            .mutualFriendCount(suggestion.getMutualCount())
            .commonGroupCount(suggestion.getGroupCount())
            .reason(reasonOf(suggestion))
            .mutualFriendsPreview(previews.getOrDefault(suggestion.getUserId(), List.of()))
            .build())
        .toList());
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> dismissSuggestion(Long userId, UserEntity me) {
    if (!this.userRepository.existsById(userId)) {
      return userNotFound();
    }
    this.dismissalRepository.dismiss(me.getId(), userId, this.meetingTimeUtil.now());
    return ResponseDto.success(null);
  }

  private static FriendSuggestionReasonEnum reasonOf(Suggestion suggestion) {
    if (suggestion.getMutualCount() > 0) {
      return FriendSuggestionReasonEnum.MUTUAL_FRIENDS;
    }
    return suggestion.getGroupCount() > 0 ? FriendSuggestionReasonEnum.SAME_GROUP
        : FriendSuggestionReasonEnum.NEW_MEMBER;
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
