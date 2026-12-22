package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.eduSocialMedia.SocialTestBase;
import com.eduSocialMedia.dtos.friends.FriendResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.enums.RelationshipStatusEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientFriendService;

class ClientFriendServiceImplTest extends SocialTestBase {
  private static final Pageable PAGE = PageRequest.of(0, 20);

  @Autowired
  private ClientFriendService service;

  private UserEntity me;
  private UserEntity an;
  private UserEntity binh;
  private UserEntity chi;

  @BeforeEach
  void setUp() {
    me = createUser("Tôi");
    an = createUser("An");
    binh = createUser("Bình 100%");
    chi = createUser("Chi");
    befriend(an, chi, binh, me);
    befriend(me, binh);
  }

  @Test
  void listsFriendsByNameWithMutualFriends() {
    List<FriendResponseDto> friends = find(an, null);

    assertThat(friends).extracting(friend -> friend.getUser().getFullName())
        .containsExactly("Bình 100%", "Chi", "Tôi");
    // Bình and me both know An
    assertThat(friends).extracting(FriendResponseDto::getMutualFriendCount).containsExactly(1L, 1L, 0L);
    assertThat(friends).allSatisfy(friend -> assertThat(friend.getFriendsSince()).isNotNull());

    assertThat(find(me, null)).hasSize(2);
    assertThat(find(an, "bÌn")).hasSize(1);
    assertThat(find(an, "0%")).hasSize(1);
    assertThat(find(an, "%h")).isEmpty();
  }

  @Test
  void ignoresTheRequestedSortAndLimitsTheSize() {
    var page = data(service.find(null, null, PageRequest.of(0, 1000, Sort.by("nope")), me));

    assertThat(page.getSize()).isEqualTo(50);
    assertThat(page.getItems()).hasSize(2);
  }

  @Test
  void hidesWhoeverIsBlocked() {
    block(chi, me);
    assertThat(find(an, null)).extracting(friend -> friend.getUser().getId()).doesNotContain(chi.getId());
    // An still sees Chi
    assertThat(data(service.find(null, null, PAGE, an)).getItems()).hasSize(3);

    assertNotFound(service.find(chi.getId(), null, PAGE, me), "User not found");
    assertNotFound(service.find(me.getId(), null, PAGE, chi), "User not found");
    assertNotFound(service.findMutual(chi.getId(), PAGE, me), "User not found");

    assertNotFound(service.getRelationship(chi.getId(), me), "User not found");
    RelationshipResponseDto blocked = data(service.getRelationship(me.getId(), chi));
    assertThat(blocked.getStatus()).isEqualTo(RelationshipStatusEnum.BLOCKED);
    assertThat(blocked.getFriendCount()).isZero();
  }

  @Test
  void findsMutualFriends() {
    assertThat(data(service.findMutual(an.getId(), PAGE, me)).getItems())
        .extracting(user -> user.getId()).containsExactly(binh.getId());
    assertNotFound(service.findMutual(Long.MAX_VALUE, PAGE, me), "User not found");
  }

  @Test
  void describesRelationshipsOneByOneAndTogether() {
    UserEntity sent = createUser("Sent");
    UserEntity received = createUser("Received");
    UserEntity blocked = createUser("Blocked");
    UserEntity inactive = createUser("Inactive");
    Long sentId = request(me, sent).getId();
    Long receivedId = request(received, me).getId();
    block(me, blocked);
    deactivate(inactive);

    List<RelationshipResponseDto> relationships = data(service.getRelationships(List.of(received.getId(),
        blocked.getId(), sent.getId(), an.getId(), chi.getId(), me.getId(), inactive.getId(), an.getId(),
        Long.MAX_VALUE), me));

    assertThat(relationships).extracting(RelationshipResponseDto::getStatus).containsExactly(
        RelationshipStatusEnum.REQUEST_RECEIVED, RelationshipStatusEnum.REQUEST_SENT, RelationshipStatusEnum.FRIENDS,
        RelationshipStatusEnum.NONE, RelationshipStatusEnum.SELF);
    assertThat(relationships).extracting(RelationshipResponseDto::getRequestId)
        .containsExactly(receivedId, sentId, null, null, null);
    assertThat(relationships).extracting(RelationshipResponseDto::getMutualFriendCount)
        .containsExactly(0L, 0L, 1L, 1L, 0L);
    for (RelationshipResponseDto relationship : relationships) {
      assertThat(data(service.getRelationship(relationship.getUserId(), me))).usingRecursiveComparison()
          .isEqualTo(relationship);
    }

    assertThat(service.getRelationships(LongStream.rangeClosed(1, 51).boxed().toList(), me).getStatusCode().value())
        .isEqualTo(400);
  }

  private List<FriendResponseDto> find(UserEntity owner, String keyword) {
    return data(service.find(owner.getId(), keyword, PAGE, me)).getItems();
  }
}
