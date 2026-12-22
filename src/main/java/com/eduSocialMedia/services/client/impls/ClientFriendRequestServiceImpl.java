package com.eduSocialMedia.services.client.impls;

import java.time.Duration;
import java.time.LocalDateTime;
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
import com.eduSocialMedia.contants.SocialEventType;
import com.eduSocialMedia.converters.UserConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCountResponseDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCreateDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.realtime.SocialEventData;
import com.eduSocialMedia.dtos.realtime.SocialEventDto;
import com.eduSocialMedia.enums.FriendRequestStatusEnum;
import com.eduSocialMedia.repositories.FriendRequestRepository;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.FriendRequestEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.RelationshipService;
import com.eduSocialMedia.services.client.ClientFriendRequestService;
import com.eduSocialMedia.utils.FriendRequestLimitUtil;
import com.eduSocialMedia.utils.FriendshipUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class ClientFriendRequestServiceImpl implements ClientFriendRequestService {
  private static final Duration COOLDOWN = Duration.ofDays(7);
  private static final int MAX_FRIENDS = 5_000;

  private final FriendRequestRepository friendRequestRepository;
  private final FriendshipRepository friendshipRepository;
  private final UserRepository userRepository;
  private final UserConverter userConverter;
  private final FriendshipUtil friendshipUtil;
  private final RelationshipService relationshipService;
  private final FriendRequestLimitUtil friendRequestLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final RealtimeService realtimeService;

  ClientFriendRequestServiceImpl(FriendRequestRepository friendRequestRepository,
      FriendshipRepository friendshipRepository, UserRepository userRepository, UserConverter userConverter,
      FriendshipUtil friendshipUtil, RelationshipService relationshipService,
      FriendRequestLimitUtil friendRequestLimitUtil, MeetingTimeUtil meetingTimeUtil,
      RealtimeService realtimeService) {
    this.friendRequestRepository = friendRequestRepository;
    this.friendshipRepository = friendshipRepository;
    this.userRepository = userRepository;
    this.userConverter = userConverter;
    this.friendshipUtil = friendshipUtil;
    this.relationshipService = relationshipService;
    this.friendRequestLimitUtil = friendRequestLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.realtimeService = realtimeService;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<FriendRequestResponseDto>>> findReceived(Pageable pageable,
      UserEntity me) {
    return ResponseDto.success(toDtos(this.friendRequestRepository.findPendingReceived(me.getId(),
        QueryUtil.unsorted(pageable)), FriendRequestEntity::getSender, me));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<FriendRequestResponseDto>>> findSent(Pageable pageable,
      UserEntity me) {
    return ResponseDto.success(toDtos(this.friendRequestRepository.findPendingSent(me.getId(),
        QueryUtil.unsorted(pageable)), FriendRequestEntity::getReceiver, me));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<FriendRequestCountResponseDto>> count(UserEntity me) {
    return ResponseDto.success(
        new FriendRequestCountResponseDto(this.friendRequestRepository.countPendingReceived(me.getId())));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RelationshipResponseDto>> create(FriendRequestCreateDto createDto,
      UserEntity me) {
    Long meId = me.getId();
    Long otherId = createDto.getUserId();
    if (otherId.equals(meId)) {
      return ResponseDto.badRequest(List.of(SocialErrorCode.CANNOT_FRIEND_SELF));
    }
    Map<Long, UserEntity> users = lock(meId, otherId);
    UserEntity other = users.get(otherId);
    if (!isActive(other)) {
      return ResponseDto.notFound("User not found");
    }
    if (this.friendshipUtil.isBlockedEitherWay(meId, otherId)) {
      return ResponseDto.forbidden(List.of(SocialErrorCode.BLOCKED));
    }
    if (this.friendshipUtil.areFriends(meId, otherId)) {
      return ResponseDto.conflict(List.of(SocialErrorCode.ALREADY_FRIENDS));
    }

    FriendRequestEntity pending = this.friendRequestRepository.findPendingBetween(meId, otherId).orElse(null);
    if (pending != null) {
      return pending.getSender().getId().equals(meId)
          ? ResponseDto.conflict(List.of(SocialErrorCode.REQUEST_ALREADY_SENT))
          : befriend(pending, users.get(meId), other);
    }

    LocalDateTime now = this.meetingTimeUtil.now();
    if (isCoolingDown(meId, otherId, now)) {
      return ResponseDto.conflict(List.of(SocialErrorCode.REQUEST_COOLDOWN));
    }
    if (!this.friendRequestLimitUtil.tryAcquire(meId, now)) {
      return ResponseDto.tooManyRequests(List.of(SocialErrorCode.TOO_MANY_REQUESTS));
    }
    if (hasTooManyFriends(meId, otherId)) {
      return ResponseDto.conflict(List.of(SocialErrorCode.FRIEND_LIMIT_REACHED));
    }

    FriendRequestEntity request = this.friendRequestRepository
        .save(FriendRequestEntity.builder().sender(users.get(meId)).receiver(other).build());
    RelationshipResponseDto relationship = this.relationshipService.get(meId, otherId);
    send(otherId, SocialEventType.FRIEND_REQUEST_RECEIVED, new SocialEventData.FriendRequestReceived(
        toDto(request, users.get(meId), relationship.getMutualFriendCount())));
    return ResponseDto.created(relationship);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RelationshipResponseDto>> accept(Long id, UserEntity me) {
    FriendRequestEntity request = this.friendRequestRepository.findById(id).orElse(null);
    if (request == null) {
      return requestNotFound();
    }
    if (!request.getReceiver().getId().equals(me.getId())) {
      return ResponseDto.forbidden(List.of(SocialErrorCode.NOT_REQUEST_RECEIVER));
    }
    if (request.getStatus() != FriendRequestStatusEnum.PENDING) {
      return requestNotPending();
    }

    Long senderId = request.getSender().getId();
    Map<Long, UserEntity> users = lock(me.getId(), senderId);
    if (!isActive(users.get(senderId))) {
      return ResponseDto.notFound("User not found");
    }
    if (this.friendshipUtil.isBlockedEitherWay(me.getId(), senderId)) {
      return ResponseDto.forbidden(List.of(SocialErrorCode.BLOCKED));
    }
    return befriend(request, users.get(me.getId()), users.get(senderId));
  }

  // The sender is not told
  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> decline(Long id, UserEntity me) {
    FriendRequestEntity request = this.friendRequestRepository.findById(id).orElse(null);
    if (request == null) {
      return requestNotFound();
    }
    if (!request.getReceiver().getId().equals(me.getId())) {
      return ResponseDto.forbidden(List.of(SocialErrorCode.NOT_REQUEST_RECEIVER));
    }
    return close(request, FriendRequestStatusEnum.DECLINED) ? ResponseDto.success(null) : requestNotPending();
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> cancel(Long id, UserEntity me) {
    FriendRequestEntity request = this.friendRequestRepository.findById(id).orElse(null);
    if (request == null) {
      return requestNotFound();
    }
    if (!request.getSender().getId().equals(me.getId())) {
      return ResponseDto.forbidden(List.of(SocialErrorCode.NOT_REQUEST_SENDER));
    }
    if (!close(request, FriendRequestStatusEnum.CANCELED)) {
      return requestNotPending();
    }
    send(request.getReceiver().getId(), SocialEventType.FRIEND_REQUEST_CANCELED,
        new SocialEventData.FriendRequestCanceled(id, me.getId()));
    return ResponseDto.success(null);
  }

  /** Accepts the request of sender. The caller holds the lock on both users. */
  private ResponseEntity<ResponseDto<RelationshipResponseDto>> befriend(FriendRequestEntity request, UserEntity me,
      UserEntity sender) {
    if (hasTooManyFriends(me.getId(), sender.getId())) {
      return ResponseDto.conflict(List.of(SocialErrorCode.FRIEND_LIMIT_REACHED));
    }
    // Canceling and declining take no lock: they may have closed the request since it was read
    if (!close(request, FriendRequestStatusEnum.ACCEPTED)) {
      return requestNotPending();
    }
    this.friendshipUtil.createFriendship(me, sender);

    RelationshipResponseDto relationship = this.relationshipService.get(me.getId(), sender.getId());
    send(sender.getId(), SocialEventType.FRIEND_REQUEST_ACCEPTED, new SocialEventData.FriendRequestAccepted(
        this.userConverter.toUserBriefResponseDto(me), relationship.getMutualFriendCount()));
    return ResponseDto.success(relationship);
  }

  private Map<Long, UserEntity> lock(Long a, Long b) {
    return this.userRepository.lockAllByIds(List.of(a, b)).stream()
        .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
  }

  private boolean close(FriendRequestEntity request, FriendRequestStatusEnum status) {
    return this.friendRequestRepository.close(request.getId(), status, this.meetingTimeUtil.now()) == 1;
  }

  private boolean isCoolingDown(Long senderId, Long receiverId, LocalDateTime now) {
    return this.friendRequestRepository
        .findFirstBySenderIdAndReceiverIdAndStatusOrderByRespondedAtDesc(senderId, receiverId,
            FriendRequestStatusEnum.DECLINED)
        .filter(declined -> declined.getRespondedAt().plus(COOLDOWN).isAfter(now))
        .isPresent();
  }

  private boolean hasTooManyFriends(Long a, Long b) {
    return this.friendshipRepository.countByUserId(a) >= MAX_FRIENDS
        || this.friendshipRepository.countByUserId(b) >= MAX_FRIENDS;
  }

  private void send(Long userId, String type, Object data) {
    this.realtimeService.sendToUser(userId, RealtimeService.SOCIAL,
        SocialEventDto.of(type, data, this.meetingTimeUtil.now()));
  }

  private ResponseSpecification<FriendRequestResponseDto> toDtos(Page<FriendRequestEntity> page,
      Function<FriendRequestEntity, UserEntity> otherOf, UserEntity me) {
    Map<Long, Long> mutualCounts = this.friendshipUtil.mutualFriendCounts(me.getId(),
        page.getContent().stream().map(request -> otherOf.apply(request).getId()).toList());
    return ResponseSpecification.of(page, page.getContent().stream().map(request -> {
      UserEntity other = otherOf.apply(request);
      return toDto(request, other, mutualCounts.get(other.getId()));
    }).toList());
  }

  private FriendRequestResponseDto toDto(FriendRequestEntity request, UserEntity other, Long mutualFriendCount) {
    return FriendRequestResponseDto.builder()
        .id(request.getId())
        .user(this.userConverter.toUserBriefResponseDto(other))
        .mutualFriendCount(mutualFriendCount)
        .createdAt(request.getCreatedAt())
        .build();
  }

  private static boolean isActive(UserEntity user) {
    return user != null && Boolean.TRUE.equals(user.getIsActive()) && !Boolean.TRUE.equals(user.getIsDeleted());
  }

  private static <T> ResponseEntity<ResponseDto<T>> requestNotFound() {
    return ResponseDto.notFound("Friend request not found");
  }

  private static <T> ResponseEntity<ResponseDto<T>> requestNotPending() {
    return ResponseDto.conflict(List.of(SocialErrorCode.REQUEST_NOT_PENDING));
  }
}
