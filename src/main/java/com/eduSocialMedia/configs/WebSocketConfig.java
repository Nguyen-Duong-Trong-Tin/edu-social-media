package com.eduSocialMedia.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
  private static final long HEARTBEAT_MS = 10_000;

  private final StompAuthChannelInterceptor stompAuthChannelInterceptor;
  private final WebSocketSessionRegistry webSocketSessionRegistry;
  private final String allowedOrigins;

  WebSocketConfig(StompAuthChannelInterceptor stompAuthChannelInterceptor,
      WebSocketSessionRegistry webSocketSessionRegistry,
      @Value("${cors.allowed_origins}") String allowedOrigins) {
    this.stompAuthChannelInterceptor = stompAuthChannelInterceptor;
    this.webSocketSessionRegistry = webSocketSessionRegistry;
    this.allowedOrigins = allowedOrigins;
  }

  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {
    registry.addEndpoint("/ws").setAllowedOriginPatterns(CorsConfig.parseOrigins(this.allowedOrigins));
  }

  @Override
  public void configureMessageBroker(MessageBrokerRegistry registry) {
    registry.enableSimpleBroker("/queue")
        .setHeartbeatValue(new long[] { HEARTBEAT_MS, HEARTBEAT_MS })
        .setTaskScheduler(stompTaskScheduler());
    registry.setApplicationDestinationPrefixes("/app");
    registry.setUserDestinationPrefix("/user");
  }

  @Override
  public void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(this.stompAuthChannelInterceptor);
  }

  @Override
  public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
    registration.addDecoratorFactory(this.webSocketSessionRegistry);
  }

  // Sends the heartbeats. Separate from the taskScheduler of the @Scheduled jobs
  @Bean
  ThreadPoolTaskScheduler stompTaskScheduler() {
    ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(1);
    scheduler.setThreadNamePrefix("stomp-heartbeat-");
    return scheduler;
  }
}
