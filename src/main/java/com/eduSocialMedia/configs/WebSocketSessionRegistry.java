package com.eduSocialMedia.configs;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.user.SimpSession;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;

import com.eduSocialMedia.dtos.realtime.TokensRevokedEvent;

import lombok.extern.slf4j.Slf4j;

/**
 * Closes the connections of users who were logged out. STOMP only checks the token when it connects.
 */
@Slf4j
@Component
public class WebSocketSessionRegistry implements WebSocketHandlerDecoratorFactory {
  private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
  // Lazy: the registry of users needs the WebSocket configuration, which needs this class
  private final ObjectProvider<SimpUserRegistry> userRegistry;

  WebSocketSessionRegistry(ObjectProvider<SimpUserRegistry> userRegistry) {
    this.userRegistry = userRegistry;
  }

  @Override
  public WebSocketHandler decorate(WebSocketHandler handler) {
    return new WebSocketHandlerDecorator(handler) {
      @Override
      public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        sessions.put(session.getId(), session);
        super.afterConnectionEstablished(session);
      }

      @Override
      public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        sessions.remove(session.getId());
        super.afterConnectionClosed(session, status);
      }
    };
  }

  @EventListener
  public void onTokensRevoked(TokensRevokedEvent event) {
    SimpUser user = this.userRegistry.getObject().getUser(event.userId().toString());
    if (user == null) {
      return;
    }
    for (SimpSession userSession : user.getSessions()) {
      WebSocketSession session = this.sessions.get(userSession.getId());
      if (session != null) {
        close(session);
      }
    }
  }

  private void close(WebSocketSession session) {
    try {
      session.close(CloseStatus.POLICY_VIOLATION);
    } catch (IOException ex) {
      log.warn("Could not close the connection of a logged out user", ex);
    }
  }
}
