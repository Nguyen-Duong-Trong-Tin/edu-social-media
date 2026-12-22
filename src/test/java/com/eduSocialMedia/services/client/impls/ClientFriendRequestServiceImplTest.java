package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.eduSocialMedia.SocialTestBase;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCreateDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.realtime.SocialEventData;
import com.eduSocialMedia.dtos.realtime.SocialEventDto;
import com.eduSocialMedia.enums.FriendRequestStatusEnum;
import com.eduSocialMedia.enums.RelationshipStatusEnum;
import com.eduSocialMedia.repositories.entities.FriendRequestEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.services.client.ClientFriendRequestService;
import com.eduSocialMedia.services.client.ClientFriendService;

import jakarta.persistence.EntityManager;

class ClientFriendRequestServiceImplTest extends SocialTestBase {
  private static final Pageable PAGE = PageRequest.of(0, 20);

  @Autowired
  private ClientFriendRequestService service;
  @Autowired
  private ClientFriendService friendService;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @Autowired
  private EntityManager entityManager;

  private UserEntity an;
  private UserEntity binh;

  @BeforeEach
  void setUp() {
    an = createUser("An");
    binh = createUser("Bình");
  }

  @Test
  void sendsARequestAndTellsTheReceiver() {
    UserEntity chi = createUser("Chi");
    befriend(chi, an, binh);

    var response = send(an, binh);

    assertThat(response.getStatusCode().value()).isEqualTo(201);
    RelationshipResponseDto relationship = data(response);
    assertThat(relationship.getStatus()).isEqualTo(RelationshipStatusEnum.REQUEST_SENT);
    assertThat(relationship.getMutualFriendCount()).isOne();

    SocialEventDto event = sentTo(binh);
    assertThat(event.getType()).isEqualTo("FRIEND_REQUEST_RECEIVED");
    var request = ((SocialEventData.FriendRequestReceived) event.getData()).request();
    assertThat(request.getId()).isEqualTo(relationship.getRequestId());
    assertThat(request.getUser().getId()).isEqualTo(an.getId());
    assertThat(request.getMutualFriendCount()).isOne();
    assertThat(request.getCreatedAt()).isNotNull();

    assertThat(data(service.count(binh)).getReceived()).isOne();
    assertThat(data(service.findReceived(PAGE, binh)).getItems()).singleElement()
        .satisfies(item -> assertThat(item.getUser().getId()).isEqualTo(an.getId()));
    assertThat(data(service.findSent(PAGE, an)).getItems()).singleElement()
        .satisfies(item -> assertThat(item.getUser().getId()).isEqualTo(binh.getId()));
  }

  @Test
  void refusesPointlessRequests() {
    assertError(send(an, an), 400, "CANNOT_FRIEND_SELF");
    assertNotFound(service.create(new FriendRequestCreateDto(Long.MAX_VALUE), an), "User not found");

    UserEntity inactive = createUser("Inactive");
    deactivate(inactive);
    assertNotFound(send(an, inactive), "User not found");

    UserEntity blocker = createUser("Blocker");
    block(blocker, an);
    assertError(send(an, blocker), 403, "BLOCKED");
    assertError(send(blocker, an), 403, "BLOCKED");

    UserEntity friend = createUser("Friend");
    befriend(an, friend);
    assertError(send(an, friend), 409, "ALREADY_FRIENDS");

    request(an, binh);
    assertError(send(an, binh), 409, "REQUEST_ALREADY_SENT");
    verifyNoInteractions(realtimeService);
  }

  @Test
  void sendingToSomeoneWhoAskedMeAcceptsTheirRequest() {
    FriendRequestEntity request = request(binh, an);

    var response = send(an, binh);

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(data(response).getStatus()).isEqualTo(RelationshipStatusEnum.FRIENDS);
    assertThat(statusOf(request)).isEqualTo("ACCEPTED");
    assertThat(sentTo(binh).getType()).isEqualTo("FRIEND_REQUEST_ACCEPTED");
    verifyNoMoreInteractions(realtimeService);
  }

  @Test
  void aRefusedSenderWaitsSevenDays() {
    FriendRequestEntity request = request(an, binh);
    data(service.decline(request.getId(), binh));
    // The next call is another transaction in real life
    entityManager.clear();
    verifyNoInteractions(realtimeService);

    assertError(send(an, binh), 409, "REQUEST_COOLDOWN");
    // The one who refused does not wait
    data(service.cancel(data(send(binh, an)).getRequestId(), binh));

    jdbcTemplate.update("update friend_requests set responded_at = ? where id = ?", daysAgo(7).minusMinutes(1),
        request.getId());
    entityManager.clear();
    assertThat(send(an, binh).getStatusCode().value()).isEqualTo(201);
  }

  @Test
  void sendsAtMostThirtyRequestsAnHour() {
    for (int i = 0; i < 30; i++) {
      assertThat(send(an, createUser("User " + i)).getStatusCode().value()).isEqualTo(201);
    }
    assertError(send(an, binh), 429, "TOO_MANY_REQUESTS");
  }

  @Test
  void nobodyHasMoreThanFiveThousandFriends() {
    FriendRequestEntity request = request(binh, an);
    jdbcTemplate.update("insert into users (full_name, slug, email, password, token_version) select 'x',"
        + " 'limit-test-' || n, 'limit-test-' || n || '@example.com', 'x', 0 from generate_series(1, 5000) n");
    jdbcTemplate.update("insert into friendships (user_id, friend_id) select ?, id from users"
        + " where slug like 'limit-test-%'", binh.getId());

    assertError(service.accept(request.getId(), an), 409, "FRIEND_LIMIT_REACHED");
    assertThat(statusOf(request)).isEqualTo("PENDING");
    assertError(send(createUser("Chi"), binh), 409, "FRIEND_LIMIT_REACHED");
  }

  @Test
  void acceptingMakesBothFriendsAndTellsTheSender() {
    FriendRequestEntity request = request(an, binh);
    assertError(service.accept(request.getId(), an), 403, "NOT_REQUEST_RECEIVER");

    assertThat(data(service.accept(request.getId(), binh)).getStatus()).isEqualTo(RelationshipStatusEnum.FRIENDS);

    assertThat(friendshipUtil.areFriends(an.getId(), binh.getId())).isTrue();
    assertThat(friendshipUtil.areFriends(binh.getId(), an.getId())).isTrue();
    SocialEventDto event = sentTo(an);
    assertThat(event.getType()).isEqualTo("FRIEND_REQUEST_ACCEPTED");
    assertThat(((SocialEventData.FriendRequestAccepted) event.getData()).user().getId()).isEqualTo(binh.getId());
    assertThat(data(service.count(binh)).getReceived()).isZero();

    // Unfriending tells nobody
    data(friendService.unfriend(an.getId(), binh));
    assertThat(friendshipUtil.areFriends(an.getId(), binh.getId())).isFalse();
    assertError(friendService.unfriend(an.getId(), binh), 409, "NOT_FRIENDS");
    verifyNoMoreInteractions(realtimeService);
  }

  @Test
  void onlyTheSenderCancels() {
    FriendRequestEntity request = request(an, binh);
    assertError(service.cancel(request.getId(), binh), 403, "NOT_REQUEST_SENDER");
    assertError(service.decline(request.getId(), an), 403, "NOT_REQUEST_RECEIVER");

    data(service.cancel(request.getId(), an));

    SocialEventDto event = sentTo(binh);
    assertThat(event.getType()).isEqualTo("FRIEND_REQUEST_CANCELED");
    assertThat(event.getData())
        .isEqualTo(new SocialEventData.FriendRequestCanceled(request.getId(), an.getId()));
    assertThat(statusOf(request)).isEqualTo("CANCELED");
  }

  @Test
  void aClosedRequestStaysClosed() {
    FriendRequestEntity request = request(an, binh);
    request.setStatus(FriendRequestStatusEnum.CANCELED);
    request.setRespondedAt(LocalDateTime.now());
    friendRequestRepository.saveAndFlush(request);

    assertError(service.accept(request.getId(), binh), 409, "REQUEST_NOT_PENDING");
    assertError(service.decline(request.getId(), binh), 409, "REQUEST_NOT_PENDING");
    assertError(service.cancel(request.getId(), an), 409, "REQUEST_NOT_PENDING");
    assertNotFound(service.accept(Long.MAX_VALUE, binh), "Friend request not found");
    verifyNoInteractions(realtimeService);
  }

  private ResponseEntity<ResponseDto<RelationshipResponseDto>> send(UserEntity from, UserEntity to) {
    return service.create(new FriendRequestCreateDto(to.getId()), from);
  }

  private String statusOf(FriendRequestEntity request) {
    return jdbcTemplate.queryForObject("select status from friend_requests where id = ?", String.class,
        request.getId());
  }

  private SocialEventDto sentTo(UserEntity user) {
    ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
    verify(realtimeService).sendToUser(eq(user.getId()), eq(RealtimeService.SOCIAL), event.capture());
    return (SocialEventDto) event.getValue();
  }
}
