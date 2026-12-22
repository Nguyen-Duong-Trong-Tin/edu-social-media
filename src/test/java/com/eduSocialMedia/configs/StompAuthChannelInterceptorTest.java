package com.eduSocialMedia.configs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import com.eduSocialMedia.dtos.realtime.StompPrincipal;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.utils.JwtUtil;

class StompAuthChannelInterceptorTest {
  private final JwtUtil jwtUtil = mock(JwtUtil.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final StompAuthChannelInterceptor interceptor = new StompAuthChannelInterceptor(jwtUtil, userRepository);

  @BeforeEach
  void setUp() {
    when(jwtUtil.validateAndExtractAC(any())).thenReturn(Map.of("status", "invalid"));
    when(jwtUtil.validateAndExtractAC("user")).thenReturn(success("a@t", "USER"));
    when(jwtUtil.validateAndExtractAC("admin")).thenReturn(success("a@t", "ACCOUNT"));
    when(jwtUtil.validateAndExtractAC("inactive")).thenReturn(success("b@t", "USER"));
    when(userRepository.findByEmailAndIsDeletedFalseAndIsActiveTrue(any())).thenReturn(Optional.empty());
    when(userRepository.findByEmailAndIsDeletedFalseAndIsActiveTrue("a@t"))
        .thenReturn(Optional.of(UserEntity.builder().id(7L).build()));
  }

  @ParameterizedTest
  @EnumSource(value = StompCommand.class, names = { "CONNECT", "STOMP" })
  void connectsUsersUnderTheirId(StompCommand command) {
    StompHeaderAccessor accessor = accessor(command);
    accessor.setNativeHeader("Authorization", "Bearer user");

    send(accessor);

    assertThat(accessor.getUser().getName()).isEqualTo("7");
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "user", "Bearer wrong", "Bearer admin", "Bearer inactive" })
  void refusesOtherConnections(String header) {
    StompHeaderAccessor accessor = accessor(StompCommand.CONNECT);
    if (!header.isEmpty()) {
      accessor.setNativeHeader("Authorization", header);
    }
    assertThatThrownBy(() -> send(accessor)).isInstanceOf(MessagingException.class);
  }

  @Test
  void allowsOnlyTheUsersOwnQueues() {
    send(subscribe("/user/queue/meetings", true));

    assertThatThrownBy(() -> send(subscribe("/user/queue/meetings", false))).isInstanceOf(MessagingException.class);
    for (String other : new String[] { "/topic/x", "/queue/meetings", "/queue/meetings-user123", "/user/8/queue/x" }) {
      assertThatThrownBy(() -> send(subscribe(other, true))).isInstanceOf(MessagingException.class);
    }
  }

  @Test
  void refusesMessagesFromClients() {
    StompHeaderAccessor accessor = accessor(StompCommand.SEND);
    accessor.setUser(new StompPrincipal("7"));
    accessor.setDestination("/user/8/queue/meetings");
    assertThatThrownBy(() -> send(accessor)).isInstanceOf(MessagingException.class);
  }

  private static Map<String, Object> success(String email, String role) {
    return Map.of("status", "success", "data", Map.of("email", email, "role", role));
  }

  private static StompHeaderAccessor subscribe(String destination, boolean connected) {
    StompHeaderAccessor accessor = accessor(StompCommand.SUBSCRIBE);
    accessor.setDestination(destination);
    if (connected) {
      accessor.setUser(new StompPrincipal("7"));
    }
    return accessor;
  }

  private static StompHeaderAccessor accessor(StompCommand command) {
    StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
    accessor.setLeaveMutable(true);
    return accessor;
  }

  private void send(StompHeaderAccessor accessor) {
    Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    interceptor.preSend(message, null);
  }
}
