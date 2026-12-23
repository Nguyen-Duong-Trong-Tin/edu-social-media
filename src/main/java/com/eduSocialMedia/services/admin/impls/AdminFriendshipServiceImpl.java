package com.eduSocialMedia.services.admin.impls;

import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.UserConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.blocks.BlockedUserResponseDto;
import com.eduSocialMedia.dtos.friends.AdminFriendResponseDto;
import com.eduSocialMedia.dtos.friends.FriendshipStatsResponseDto;
import com.eduSocialMedia.enums.FriendRequestStatusEnum;
import com.eduSocialMedia.repositories.FriendRequestRepository;
import com.eduSocialMedia.repositories.FriendRequestRepository.DailyAccepted;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.UserBlockRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.FriendshipEntity;
import com.eduSocialMedia.repositories.entities.UserBlockEntity;
import com.eduSocialMedia.services.admin.AdminFriendshipService;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class AdminFriendshipServiceImpl implements AdminFriendshipService {
  private static final int STATS_DAYS = 30;
  private static final int NEW_DAYS = 7;

  private final FriendshipRepository friendshipRepository;
  private final FriendRequestRepository friendRequestRepository;
  private final UserBlockRepository userBlockRepository;
  private final UserRepository userRepository;
  private final UserConverter userConverter;
  private final MeetingTimeUtil meetingTimeUtil;

  AdminFriendshipServiceImpl(FriendshipRepository friendshipRepository,
      FriendRequestRepository friendRequestRepository, UserBlockRepository userBlockRepository,
      UserRepository userRepository, UserConverter userConverter, MeetingTimeUtil meetingTimeUtil) {
    this.friendshipRepository = friendshipRepository;
    this.friendRequestRepository = friendRequestRepository;
    this.userBlockRepository = userBlockRepository;
    this.userRepository = userRepository;
    this.userConverter = userConverter;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  // The same friends as the user sees, so the list has as many as friendCount says
  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<AdminFriendResponseDto>>> findFriends(Long userId,
      Pageable pageable) {
    if (isMissing(userId)) {
      return ResponseDto.notFound("User not found");
    }
    Page<FriendshipEntity> page = this.friendshipRepository.findFriends(userId, userId,
        QueryUtil.containsPattern(null), QueryUtil.unsorted(pageable));
    return ResponseDto.success(ResponseSpecification.of(page, page.getContent().stream()
        .map(friendship -> new AdminFriendResponseDto(
            this.userConverter.toUserBriefResponseDto(friendship.getFriend()), friendship.getCreatedAt()))
        .toList()));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<BlockedUserResponseDto>>> findBlocks(Long userId,
      Pageable pageable) {
    if (isMissing(userId)) {
      return ResponseDto.notFound("User not found");
    }
    Page<UserBlockEntity> page = this.userBlockRepository.findBlocked(userId, QueryUtil.unsorted(pageable));
    return ResponseDto.success(ResponseSpecification.of(page, page.getContent().stream()
        .map(block -> new BlockedUserResponseDto(this.userConverter.toUserBriefResponseDto(block.getBlocked()),
            block.getCreatedAt()))
        .toList()));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<FriendshipStatsResponseDto>> getStats() {
    LocalDate today = this.meetingTimeUtil.now().toLocalDate();
    LocalDate firstDay = today.minusDays(STATS_DAYS - 1);
    Map<LocalDate, Long> accepted = this.friendRequestRepository.countAcceptedByDay(firstDay.atStartOfDay()).stream()
        .collect(Collectors.toMap(DailyAccepted::getDay, DailyAccepted::getAccepted));

    // Every friendship has a row for each of the two users
    return ResponseDto.success(FriendshipStatsResponseDto.builder()
        .totalFriendships(this.friendshipRepository.count() / 2)
        .newFriendshipsLast7Days(this.friendshipRepository
            .countByCreatedAtGreaterThanEqual(today.minusDays(NEW_DAYS - 1).atStartOfDay()) / 2)
        .pendingRequests(this.friendRequestRepository.countByStatus(FriendRequestStatusEnum.PENDING))
        .totalBlocks(this.userBlockRepository.count())
        .daily(IntStream.range(0, STATS_DAYS).mapToObj(firstDay::plusDays)
            .map(date -> new FriendshipStatsResponseDto.Day(date, accepted.getOrDefault(date, 0L))).toList())
        .build());
  }

  private boolean isMissing(Long userId) {
    return this.userRepository.findByIdAndIsDeletedFalse(userId).isEmpty();
  }
}
