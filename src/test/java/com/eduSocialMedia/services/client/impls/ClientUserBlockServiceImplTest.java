package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.eduSocialMedia.SocialTestBase;
import com.eduSocialMedia.dtos.blocks.UserBlockCreateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleFindDto;
import com.eduSocialMedia.dtos.users.UserProfileResponseDto;
import com.eduSocialMedia.enums.RelationshipStatusEnum;
import com.eduSocialMedia.enums.UserArticleStatusEnum;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientUserArticleService;
import com.eduSocialMedia.services.client.ClientUserBlockService;
import com.eduSocialMedia.services.client.ClientUserService;

/**
 * Blocks, and what they and friendships change in the profile, the search and the articles.
 */
class ClientUserBlockServiceImplTest extends SocialTestBase {
  private static final Pageable PAGE = PageRequest.of(0, 20);

  @Autowired
  private ClientUserBlockService service;
  @Autowired
  private ClientUserService userService;
  @Autowired
  private ClientUserArticleService articleService;
  @Autowired
  private UserArticleRepository articleRepository;

  private UserEntity an;
  private UserEntity binh;

  @BeforeEach
  void setUp() {
    an = createUser("Zq An");
    binh = createUser("Zq Bình");
  }

  @Test
  void blockingEndsTheFriendshipAndUnblockingDoesNotBringItBack() {
    befriend(an, binh);

    data(service.create(new UserBlockCreateDto(binh.getId()), an));
    data(service.create(new UserBlockCreateDto(binh.getId()), an));

    assertThat(friendshipUtil.areFriends(an.getId(), binh.getId())).isFalse();
    assertThat(friendshipUtil.areFriends(binh.getId(), an.getId())).isFalse();
    assertThat(data(service.find(PAGE, an)).getItems()).singleElement().satisfies(block -> {
      assertThat(block.getUser().getId()).isEqualTo(binh.getId());
      assertThat(block.getBlockedAt()).isNotNull();
    });
    assertThat(data(service.find(PAGE, binh)).getItems()).isEmpty();

    data(service.delete(binh.getId(), an));
    data(service.delete(binh.getId(), an));
    assertThat(friendshipUtil.statusOf(an.getId(), binh.getId())).isEqualTo(RelationshipStatusEnum.NONE);
    verifyNoInteractions(realtimeService);
  }

  @Test
  void blockingCancelsRequestsWhoeverSentThem() {
    UserEntity chi = createUser("Chi");
    request(binh, an);
    request(an, chi);

    data(service.create(new UserBlockCreateDto(binh.getId()), an));
    data(service.create(new UserBlockCreateDto(chi.getId()), an));

    assertThat(friendRequestRepository.findPendingBetween(an.getId(), binh.getId())).isEmpty();
    assertThat(friendRequestRepository.findPendingBetween(an.getId(), chi.getId())).isEmpty();
  }

  @Test
  void refusesToBlockMyselfOrNobody() {
    assertError(service.create(new UserBlockCreateDto(an.getId()), an), 400, "CANNOT_BLOCK_SELF");
    assertNotFound(service.create(new UserBlockCreateDto(Long.MAX_VALUE), an), "User not found");
  }

  @Test
  void aProfileIsMissingForWhoeverItsOwnerBlocked() {
    UserEntity chi = createUser("Chi");
    befriend(chi, an, binh);
    befriend(an, createUser("Dũng"));

    UserProfileResponseDto profile = data(userService.findProfile(an.getSlug(), binh));
    assertThat(profile.getFullName()).isEqualTo("Zq An");
    assertThat(profile.getFriendCount()).isEqualTo(2);
    assertThat(profile.getMutualFriendCount()).isOne();
    assertThat(profile.getRelationship().getStatus()).isEqualTo(RelationshipStatusEnum.NONE);
    assertThat(data(userService.findProfile(an.getSlug(), an)).getRelationship().getStatus())
        .isEqualTo(RelationshipStatusEnum.SELF);

    block(an, binh);
    assertNotFound(userService.findProfile(an.getSlug(), binh), "User not found");
    UserProfileResponseDto blocked = data(userService.findProfile(binh.getSlug(), an));
    assertThat(blocked.getRelationship().getStatus()).isEqualTo(RelationshipStatusEnum.BLOCKED);
    assertThat(blocked.getFriendCount()).isZero();
    assertThat(blocked.getMutualFriendCount()).isZero();

    deactivate(chi);
    assertNotFound(userService.findProfile(chi.getSlug(), an), "User not found");
  }

  @Test
  void searchFindsNobodyAcrossABlock() {
    assertThat(data(userService.search("zq", null, an))).hasSize(1);

    block(an, binh);

    assertThat(data(userService.search("zq", null, an))).isEmpty();
    assertThat(data(userService.search("zq", null, binh))).isEmpty();
    assertThat(data(userService.search(an.getEmail(), null, binh))).isEmpty();
  }

  @Test
  void articlesAreSharedWithEveryoneFriendsOrNobody() {
    UserEntity stranger = createUser("Stranger");
    befriend(an, binh);
    UserArticleEntity shown = article(UserArticleStatusEnum.PUBLIC);
    UserArticleEntity friendsOnly = article(UserArticleStatusEnum.FRIENDS);
    UserArticleEntity hidden = article(UserArticleStatusEnum.PRIVATE);

    assertSees(an, shown, friendsOnly, hidden);
    assertSees(binh, shown, friendsOnly);
    assertSees(stranger, shown);

    // Even when the rows of the friendship were left behind
    block(an, binh);
    block(stranger, an);
    assertSees(an, shown, friendsOnly, hidden);
    assertSees(binh);
    assertSees(stranger);
  }

  private UserArticleEntity article(UserArticleStatusEnum status) {
    return articleRepository
        .saveAndFlush(UserArticleEntity.builder().user(an).content(status.name()).status(status).build());
  }

  /** Checks the list and the single articles of An. */
  private void assertSees(UserEntity viewer, UserArticleEntity... expected) {
    UserArticleFindDto query = new UserArticleFindDto();
    query.setUserId(an.getId());
    List<Long> expectedIds = List.of(expected).stream().map(UserArticleEntity::getId).toList();
    assertThat(data(articleService.find(query, PAGE, viewer)).getItems()).extracting(item -> item.getId())
        .containsExactlyInAnyOrderElementsOf(expectedIds);
    for (UserArticleEntity article : articleRepository.findAll(articleRepository.hasCriteria(query))) {
      assertThat(articleService.findById(article.getId(), viewer).getStatusCode().value())
          .isEqualTo(expectedIds.contains(article.getId()) ? 200 : 404);
    }
  }
}
