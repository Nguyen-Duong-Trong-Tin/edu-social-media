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
import com.eduSocialMedia.dtos.blocks.BlockedUserResponseDto;
import com.eduSocialMedia.dtos.blocks.UserBlockCreateDto;
import com.eduSocialMedia.repositories.FriendRequestRepository;
import com.eduSocialMedia.repositories.UserBlockRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserBlockEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientUserBlockService;
import com.eduSocialMedia.utils.FriendshipUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class ClientUserBlockServiceImpl implements ClientUserBlockService {
  private final UserBlockRepository userBlockRepository;
  private final FriendRequestRepository friendRequestRepository;
  private final UserRepository userRepository;
  private final UserConverter userConverter;
  private final FriendshipUtil friendshipUtil;
  private final MeetingTimeUtil meetingTimeUtil;

  ClientUserBlockServiceImpl(UserBlockRepository userBlockRepository,
      FriendRequestRepository friendRequestRepository, UserRepository userRepository, UserConverter userConverter,
      FriendshipUtil friendshipUtil, MeetingTimeUtil meetingTimeUtil) {
    this.userBlockRepository = userBlockRepository;
    this.friendRequestRepository = friendRequestRepository;
    this.userRepository = userRepository;
    this.userConverter = userConverter;
    this.friendshipUtil = friendshipUtil;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<BlockedUserResponseDto>>> find(Pageable pageable,
      UserEntity me) {
    Page<UserBlockEntity> page = this.userBlockRepository.findBlocked(me.getId(), QueryUtil.unsorted(pageable));
    return ResponseDto.success(ResponseSpecification.of(page, page.getContent().stream()
        .map(block -> new BlockedUserResponseDto(this.userConverter.toUserBriefResponseDto(block.getBlocked()),
            block.getCreatedAt()))
        .toList()));
  }

  // Nobody is told, neither the blocked user nor whoever sent the canceled request
  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> create(UserBlockCreateDto createDto, UserEntity me) {
    Long meId = me.getId();
    Long otherId = createDto.getUserId();
    if (otherId.equals(meId)) {
      return ResponseDto.badRequest(List.of(SocialErrorCode.CANNOT_BLOCK_SELF));
    }
    // Nobody can become my friend, or send me a request, between the steps below
    Map<Long, UserEntity> users = this.userRepository.lockAllByIds(List.of(meId, otherId)).stream()
        .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
    UserEntity other = users.get(otherId);
    if (other == null || Boolean.TRUE.equals(other.getIsDeleted())) {
      return ResponseDto.notFound("User not found");
    }

    if (!this.friendshipUtil.hasBlocked(meId, otherId)) {
      this.userBlockRepository.save(UserBlockEntity.builder().blocker(users.get(meId)).blocked(other).build());
      this.friendshipUtil.removeFriendship(meId, otherId);
      this.friendRequestRepository.cancelBetween(meId, otherId, this.meetingTimeUtil.now());
    }
    return ResponseDto.success(null);
  }

  // The friendship does not come back
  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long userId, UserEntity me) {
    this.userBlockRepository.deleteByBlockerIdAndBlockedId(me.getId(), userId);
    return ResponseDto.success(null);
  }
}
