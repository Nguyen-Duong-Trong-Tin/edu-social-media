package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import com.eduSocialMedia.SocialTestBase;
import com.eduSocialMedia.enums.FriendRequestStatusEnum;
import com.eduSocialMedia.enums.RelationshipStatusEnum;
import com.eduSocialMedia.repositories.FriendshipRepository;
import com.eduSocialMedia.repositories.entities.FriendRequestEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

class FriendshipUtilTest extends SocialTestBase {
  @Autowired
  private FriendshipRepository friendshipRepository;

  private UserEntity an;
  private UserEntity binh;
  private UserEntity chi;

  @BeforeEach
  void setUp() {
    an = createUser("An");
    binh = createUser("Bình");
    chi = createUser("Chi");
  }

  @Test
  void tellsWhatSomeoneIsToMe() {
    assertThat(status(an, an)).isEqualTo(RelationshipStatusEnum.SELF);
    assertThat(status(an, binh)).isEqualTo(RelationshipStatusEnum.NONE);

    FriendRequestEntity request = request(an, binh);
    assertThat(status(an, binh)).isEqualTo(RelationshipStatusEnum.REQUEST_SENT);
    assertThat(status(binh, an)).isEqualTo(RelationshipStatusEnum.REQUEST_RECEIVED);

    assertThat(friendRequestRepository.close(request.getId(), FriendRequestStatusEnum.ACCEPTED, null)).isOne();
    assertThat(friendRequestRepository.close(request.getId(), FriendRequestStatusEnum.DECLINED, null)).isZero();
    friendshipUtil.createFriendship(an, binh);
    assertThat(status(an, binh)).isEqualTo(RelationshipStatusEnum.FRIENDS);
    assertThat(status(binh, an)).isEqualTo(RelationshipStatusEnum.FRIENDS);

    block(an, binh);
    assertThat(status(an, binh)).isEqualTo(RelationshipStatusEnum.BLOCKED);
  }

  @Test
  void aFriendshipHasTwoRowsHoweverOftenItIsCreated() {
    friendshipUtil.createFriendship(an, binh);
    friendshipUtil.createFriendship(binh, an);

    assertThat(friendshipRepository.countByUserId(an.getId())).isOne();
    assertThat(friendshipRepository.countByUserId(binh.getId())).isOne();

    friendshipUtil.removeFriendship(binh.getId(), an.getId());

    assertThat(friendshipRepository.countByUserId(an.getId())).isZero();
    assertThat(friendshipRepository.countByUserId(binh.getId())).isZero();
  }

  @Test
  void aBlockIsSeenFromBothSides() {
    block(an, binh);

    assertThat(friendshipUtil.isBlockedEitherWay(an.getId(), binh.getId())).isTrue();
    assertThat(friendshipUtil.isBlockedEitherWay(binh.getId(), an.getId())).isTrue();
    assertThat(friendshipUtil.isBlockedEitherWay(an.getId(), chi.getId())).isFalse();
    assertThat(friendshipUtil.hasBlocked(an.getId(), binh.getId())).isTrue();
    assertThat(friendshipUtil.hasBlocked(binh.getId(), an.getId())).isFalse();
    assertThat(friendshipUtil.blockedEitherWayIds(an.getId())).containsExactly(binh.getId());
    assertThat(friendshipUtil.blockedEitherWayIds(binh.getId())).containsExactly(an.getId());
  }

  @Test
  void countsActiveMutualFriendsOfAWholeList() {
    UserEntity dung = createUser("Dũng");
    UserEntity gone = createUser("Gone");
    for (UserEntity friend : List.of(chi, dung, gone)) {
      friendshipUtil.createFriendship(an, friend);
      friendshipUtil.createFriendship(binh, friend);
    }
    deactivate(gone);

    assertThat(friendshipUtil.mutualFriendCount(an.getId(), binh.getId())).isEqualTo(2);
    // Chi and Dũng have An and Bình in common
    assertThat(friendshipUtil.mutualFriendCounts(chi.getId(), List.of(dung.getId(), an.getId())))
        .isEqualTo(Map.of(dung.getId(), 2L, an.getId(), 0L));
    assertThat(friendshipUtil.friendCounts(List.of(an.getId(), dung.getId())))
        .isEqualTo(Map.of(an.getId(), 2L, dung.getId(), 2L));
  }

  @Test
  void aPairHasOnlyOnePendingRequestWhoeverSentIt() {
    request(an, binh);

    assertThatThrownBy(() -> request(binh, an))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uk_friend_requests_pending_pair");
  }

  private RelationshipStatusEnum status(UserEntity me, UserEntity other) {
    return friendshipUtil.statusOf(me.getId(), other.getId());
  }
}
