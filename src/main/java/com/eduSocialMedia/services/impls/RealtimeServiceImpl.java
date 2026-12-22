package com.eduSocialMedia.services.impls;

import java.util.Collection;
import java.util.List;

import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.TransactionUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RealtimeServiceImpl implements RealtimeService {
  // Clients subscribe to /user/queue/meetings
  private static final String DESTINATION = "/queue/meetings";

  private final SimpMessagingTemplate messagingTemplate;

  RealtimeServiceImpl(SimpMessagingTemplate messagingTemplate) {
    this.messagingTemplate = messagingTemplate;
  }

  @Override
  public void sendToUser(Long userId, RealtimeEventDto event) {
    sendToUsers(List.of(userId), event);
  }

  @Override
  public void sendToUsers(Collection<Long> userIds, RealtimeEventDto event) {
    TransactionUtil.runAfterCommit(() -> userIds.forEach(userId -> send(userId, event)));
  }

  private void send(Long userId, RealtimeEventDto event) {
    try {
      this.messagingTemplate.convertAndSendToUser(userId.toString(), DESTINATION, event);
    } catch (MessagingException ex) {
      log.warn("Could not send {} to user {}", event.getType(), userId, ex);
    }
  }
}
