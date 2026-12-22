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
  private static final String MEETINGS = "/queue/meetings";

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
    sendToUsers(userIds, MEETINGS, event);
  }

  @Override
  public void sendToUser(Long userId, String destination, Object event) {
    sendToUsers(List.of(userId), destination, event);
  }

  @Override
  public void sendToUsers(Collection<Long> userIds, String destination, Object event) {
    TransactionUtil.runAfterCommit(() -> userIds.forEach(userId -> send(userId, destination, event)));
  }

  private void send(Long userId, String destination, Object event) {
    try {
      this.messagingTemplate.convertAndSendToUser(userId.toString(), destination, event);
    } catch (MessagingException ex) {
      log.warn("Could not send an event to {} of user {}", destination, userId, ex);
    }
  }
}
