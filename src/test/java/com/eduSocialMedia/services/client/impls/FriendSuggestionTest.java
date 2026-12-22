package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.eduSocialMedia.SocialTestBase;
import com.eduSocialMedia.dtos.friends.FriendSuggestionResponseDto;
import com.eduSocialMedia.enums.FriendSuggestionReasonEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.GroupTopicEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientFriendService;

import jakarta.persistence.EntityManager;

class FriendSuggestionTest extends SocialTestBase {
  @Autowired
  private ClientFriendService service;
  @Autowired
  private EntityManager entityManager;

  private UserEntity me;
  private UserEntity an;
  private UserEntity binh;

  @BeforeEach
  void setUp() {
    me = createUser("Tôi");
    an = createUser("An");
    binh = createUser("Bình");
    befriend(me, an, binh);
  }

  @Test
  void ranksByMutualFriendsThenByCommonGroups() {
    // Created first, so that the order cannot come from the ids
    UserEntity twoMutual = createUser("Two mutual");
    UserEntity mutualAndGroup = createUser("One mutual, one group");
    UserEntity oneMutual = createUser("One mutual");
    UserEntity twoGroups = createUser("Two groups");
    UserEntity oneGroup = createUser("One group");
    UserEntity newest = createUser("Newest");
    befriend(an, twoMutual, mutualAndGroup, oneMutual);
    befriend(binh, twoMutual);
    createGroup(false, me, twoGroups, oneGroup, mutualAndGroup, an);
    createGroup(false, me, twoGroups);

    List<FriendSuggestionResponseDto> suggestions = find(6);

    assertThat(suggestions).extracting(suggestion -> suggestion.getUser().getId()).containsExactly(
        twoMutual.getId(), mutualAndGroup.getId(), oneMutual.getId(), twoGroups.getId(), oneGroup.getId(),
        newest.getId());
    assertThat(suggestions).extracting(FriendSuggestionResponseDto::getReason).containsExactly(
        FriendSuggestionReasonEnum.MUTUAL_FRIENDS, FriendSuggestionReasonEnum.MUTUAL_FRIENDS,
        FriendSuggestionReasonEnum.MUTUAL_FRIENDS, FriendSuggestionReasonEnum.SAME_GROUP,
        FriendSuggestionReasonEnum.SAME_GROUP, FriendSuggestionReasonEnum.NEW_MEMBER);
    assertThat(suggestions).extracting(FriendSuggestionResponseDto::getMutualFriendCount)
        .containsExactly(2L, 1L, 1L, 0L, 0L, 0L);
    assertThat(suggestions).extracting(FriendSuggestionResponseDto::getCommonGroupCount)
        .containsExactly(0L, 1L, 0L, 2L, 1L, 0L);
    assertThat(suggestions.getFirst().getMutualFriendsPreview()).extracting(user -> user.getFullName())
        .containsExactly("An", "Bình");
    assertThat(suggestions.getLast().getMutualFriendsPreview()).isEmpty();

    // Ties go to the newest user, and the limit keeps the best
    assertThat(find(1)).extracting(suggestion -> suggestion.getUser().getId()).containsExactly(twoMutual.getId());
  }

  @Test
  void leavesOutWhoeverCannotBeAsked() {
    UserEntity sent = createUser("Sent");
    UserEntity received = createUser("Received");
    UserEntity blocked = createUser("Blocked");
    UserEntity blocker = createUser("Blocker");
    UserEntity dismissed = createUser("Dismissed");
    UserEntity inactive = createUser("Inactive");
    befriend(an, sent, received, blocked, blocker, dismissed, inactive, binh);
    request(me, sent);
    request(received, me);
    block(me, blocked);
    block(blocker, me);
    deactivate(inactive);
    data(service.dismissSuggestion(dismissed.getId(), me));
    data(service.dismissSuggestion(dismissed.getId(), me));

    assertThat(find(50)).extracting(suggestion -> suggestion.getUser().getId()).doesNotContain(me.getId(),
        an.getId(), binh.getId(), sent.getId(), received.getId(), blocked.getId(), blocker.getId(),
        dismissed.getId(), inactive.getId());
    assertNotFound(service.dismissSuggestion(Long.MAX_VALUE, me), "User not found");
  }

  @Test
  void deletedGroupsAndPendingMembersDoNotCount() {
    UserEntity formerMate = createUser("Former mate");
    UserEntity pending = createUser("Pending");
    createGroup(true, me, formerMate);
    GroupEntity group = createGroup(false, me);
    entityManager.persist(GroupMemberEntity.builder().group(group).user(pending)
        .status(GroupMemberStatusEnum.PENDING).build());
    entityManager.flush();

    assertThat(find(2)).allSatisfy(suggestion -> {
      assertThat(suggestion.getCommonGroupCount()).isZero();
      assertThat(suggestion.getReason()).isEqualTo(FriendSuggestionReasonEnum.NEW_MEMBER);
    });
  }

  @Test
  void previewsAtMostThreeMutualFriends() {
    UserEntity chi = createUser("Chi");
    UserEntity dung = createUser("Dũng");
    UserEntity popular = createUser("Popular");
    befriend(me, chi, dung);
    befriend(popular, an, binh, chi, dung);

    FriendSuggestionResponseDto suggestion = find(1).getFirst();
    assertThat(suggestion.getUser().getId()).isEqualTo(popular.getId());
    assertThat(suggestion.getMutualFriendCount()).isEqualTo(4);
    assertThat(suggestion.getMutualFriendsPreview()).hasSize(3);
  }

  private List<FriendSuggestionResponseDto> find(int limit) {
    entityManager.flush();
    return data(service.findSuggestions(limit, me));
  }

  private GroupEntity createGroup(boolean deleted, UserEntity... members) {
    String unique = UUID.randomUUID().toString();
    GroupTopicEntity topic = GroupTopicEntity.builder().name("Topic").slug(unique).build();
    entityManager.persist(topic);
    GroupEntity group = GroupEntity.builder().name("Group").slug(unique).groupTopic(topic).isDeleted(deleted).build();
    entityManager.persist(group);
    for (UserEntity member : members) {
      entityManager.persist(GroupMemberEntity.builder().group(group).user(member).build());
    }
    return group;
  }
}
