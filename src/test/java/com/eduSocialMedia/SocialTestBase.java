package com.eduSocialMedia;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.repositories.FriendRequestRepository;
import com.eduSocialMedia.repositories.UserBlockRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.FriendRequestEntity;
import com.eduSocialMedia.repositories.entities.UserBlockEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.FriendshipUtil;

/**
 * For tests of friends and blocks. They run on the configured database, because the rules are mostly queries. Every
 * test is rolled back.
 */
@SpringBootTest
@Transactional
public abstract class SocialTestBase {
  @MockitoBean
  protected RealtimeService realtimeService;
  @Autowired
  protected FriendshipUtil friendshipUtil;
  @Autowired
  protected UserRepository userRepository;
  @Autowired
  protected FriendRequestRepository friendRequestRepository;
  @Autowired
  protected UserBlockRepository userBlockRepository;

  protected UserEntity createUser(String name) {
    String unique = UUID.randomUUID().toString();
    return userRepository.saveAndFlush(UserEntity.builder().fullName(name).slug(unique)
        .email(unique + "@example.com").password("x").build());
  }

  protected void deactivate(UserEntity user) {
    user.setIsActive(false);
    userRepository.saveAndFlush(user);
  }

  protected void befriend(UserEntity user, UserEntity... friends) {
    for (UserEntity friend : friends) {
      friendshipUtil.createFriendship(user, friend);
    }
  }

  protected void block(UserEntity blocker, UserEntity blocked) {
    userBlockRepository.saveAndFlush(UserBlockEntity.builder().blocker(blocker).blocked(blocked).build());
  }

  protected FriendRequestEntity request(UserEntity sender, UserEntity receiver) {
    return friendRequestRepository
        .saveAndFlush(FriendRequestEntity.builder().sender(sender).receiver(receiver).build());
  }

  protected static LocalDateTime daysAgo(int days) {
    return LocalDateTime.now().minusDays(days);
  }

  protected static <T> T data(ResponseEntity<ResponseDto<T>> response) {
    assertThat(response.getStatusCode().is2xxSuccessful()).as("%s", response.getBody().getErrors()).isTrue();
    return response.getBody().getData();
  }

  protected static void assertError(ResponseEntity<? extends ResponseDto<?>> response, int status, String error) {
    assertThat(response.getStatusCode().value()).isEqualTo(status);
    assertThat(response.getBody().getErrors()).containsExactly(error);
  }

  protected static void assertNotFound(ResponseEntity<? extends ResponseDto<?>> response, String message) {
    assertThat(response.getStatusCode().value()).isEqualTo(404);
    assertThat(response.getBody().getMessage()).isEqualTo(message);
  }
}
