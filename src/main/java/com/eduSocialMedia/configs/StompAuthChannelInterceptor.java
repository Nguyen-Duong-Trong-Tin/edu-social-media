package com.eduSocialMedia.configs;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.realtime.StompPrincipal;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.utils.JwtUtil;

/**
 * Authenticates STOMP connections. Clients only listen, and only to their own queues.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {
  private static final String BEARER = "Bearer ";
  private static final String USER_QUEUES = "/user/queue/";

  private final JwtUtil jwtUtil;
  private final UserRepository userRepository;

  StompAuthChannelInterceptor(JwtUtil jwtUtil, UserRepository userRepository) {
    this.jwtUtil = jwtUtil;
    this.userRepository = userRepository;
  }

  @Override
  public Message<?> preSend(Message<?> message, MessageChannel channel) {
    StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
    StompCommand command = accessor == null ? null : accessor.getCommand();
    // Heartbeats have no command
    if (command == null) {
      return message;
    }

    switch (command) {
      // STOMP is another name of CONNECT since version 1.1 of the protocol
      case CONNECT, STOMP -> accessor.setUser(
          new StompPrincipal(authenticate(accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)).toString()));
      case SUBSCRIBE -> {
        String destination = accessor.getDestination();
        if (accessor.getUser() == null || destination == null || !destination.startsWith(USER_QUEUES)) {
          throw new MessagingException("Subscription not allowed");
        }
      }
      case SEND -> throw new MessagingException("Sending is not allowed");
      default -> {
      }
    }
    return message;
  }

  private Long authenticate(String authHeader) {
    if (authHeader == null || !authHeader.startsWith(BEARER)) {
      throw new MessagingException("Unauthorized");
    }
    Map<String, Object> validation = this.jwtUtil.validateAndExtractAC(authHeader.substring(BEARER.length()));
    if (!"success".equals(validation.get("status"))) {
      throw new MessagingException("Unauthorized");
    }

    @SuppressWarnings("unchecked")
    Map<String, String> data = (Map<String, String>) validation.get("data");
    if (!AuthTypeEnum.USER.name().equals(data.get("role"))) {
      throw new MessagingException("Unauthorized");
    }
    return this.userRepository.findByEmailAndIsDeletedFalseAndIsActiveTrue(data.get("email"))
        .map(UserEntity::getId)
        .orElseThrow(() -> new MessagingException("Unauthorized"));
  }
}
