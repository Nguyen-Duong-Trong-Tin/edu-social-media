package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import com.eduSocialMedia.SocialTestBase;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friends.AdminFriendResponseDto;
import com.eduSocialMedia.dtos.friends.FriendshipStatsResponseDto;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.enums.FriendRequestStatusEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminFriendshipService;
import com.eduSocialMedia.services.admin.AdminUserService;

class AdminFriendshipServiceImplTest extends SocialTestBase {
  @Autowired
  private AdminFriendshipService service;
  @Autowired
  private AdminUserService userService;

  @Test
  void friendsArePagedAndAsManyAsTheUserListSays() {
    UserEntity user = createUser("User");
    UserEntity gone = createUser("Gone");
    befriend(user, createUser("B"), createUser("A"), createUser("C"), gone);
    deactivate(gone);

    ResponseSpecification<AdminFriendResponseDto> page = data(service.findFriends(user.getId(), PageRequest.of(0, 2)));

    assertThat(page.getItems()).extracting(friend -> friend.getUser().getFullName()).containsExactly("A", "B");
    assertThat(page.getItems()).allMatch(friend -> friend.getFriendsSince() != null);
    assertThat(page.getTotalPages()).isEqualTo(2);
    assertThat(data(userService.findById(user.getId())).getFriendCount()).isEqualTo(3);
    UserFindDto query = new UserFindDto();
    query.setEmail(user.getEmail());
    assertThat(data(userService.find(query, PageRequest.of(0, 10))).getItems())
        .extracting(AdminUserResponseDto::getFriendCount).containsExactly(3L);
  }

  @Test
  void blocksAreOnlyThoseTheUserMade() {
    UserEntity user = createUser("User");
    UserEntity blocked = createUser("Blocked");
    block(user, blocked);
    block(createUser("Other"), user);

    assertThat(data(service.findBlocks(user.getId(), PageRequest.of(0, 10))).getItems())
        .extracting(block -> block.getUser().getId()).containsExactly(blocked.getId());
  }

  @Test
  void unknownUsersAreNotFound() {
    assertNotFound(service.findFriends(-1L, PageRequest.of(0, 10)), "User not found");
    assertNotFound(service.findBlocks(-1L, PageRequest.of(0, 10)), "User not found");
  }

  // The database may hold data already, so this compares with what was there before
  @Test
  void statsCountEachFriendshipOnceAndCoverThirtyDays() {
    FriendshipStatsResponseDto before = data(service.getStats());
    UserEntity user = createUser("User");
    befriend(user, createUser("A"), createUser("B"));
    request(user, createUser("C"));
    block(user, createUser("D"));
    accepted(user, daysAgo(0));
    accepted(user, daysAgo(3));
    accepted(user, daysAgo(3));
    accepted(user, daysAgo(30));

    FriendshipStatsResponseDto after = data(service.getStats());

    assertThat(after.getTotalFriendships() - before.getTotalFriendships()).isEqualTo(2);
    assertThat(after.getNewFriendshipsLast7Days() - before.getNewFriendshipsLast7Days()).isEqualTo(2);
    assertThat(after.getPendingRequests() - before.getPendingRequests()).isEqualTo(1);
    assertThat(after.getTotalBlocks() - before.getTotalBlocks()).isEqualTo(1);
    assertThat(after.getDaily()).hasSize(30);
    assertThat(after.getDaily().getLast().date()).isEqualTo(LocalDate.now());
    List<Long> added = LongStream.range(0, 30)
        .map(i -> after.getDaily().get((int) i).accepted() - before.getDaily().get((int) i).accepted()).boxed()
        .toList();
    assertThat(added.get(29)).isEqualTo(1);
    assertThat(added.get(26)).isEqualTo(2);
    assertThat(added.stream().mapToLong(Long::longValue).sum()).isEqualTo(3);
  }

  private void accepted(UserEntity receiver, LocalDateTime at) {
    var request = request(createUser("Sender"), receiver);
    request.setStatus(FriendRequestStatusEnum.ACCEPTED);
    request.setRespondedAt(at);
    friendRequestRepository.saveAndFlush(request);
  }
}
