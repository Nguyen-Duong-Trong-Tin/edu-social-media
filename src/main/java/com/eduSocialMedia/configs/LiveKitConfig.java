package com.eduSocialMedia.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.livekit.server.RoomServiceClient;
import io.livekit.server.WebhookReceiver;

@Configuration
public class LiveKitConfig {
  @Value("${livekit.api_url}")
  private String apiUrl;

  @Value("${livekit.api_key}")
  private String apiKey;

  @Value("${livekit.api_secret}")
  private String apiSecret;

  // Only builds the HTTP client: nothing is sent to LiveKit until a call is made
  @Bean
  public RoomServiceClient roomServiceClient() {
    return RoomServiceClient.createClient(apiUrl, apiKey, apiSecret);
  }

  @Bean
  public WebhookReceiver webhookReceiver() {
    return new WebhookReceiver(apiKey, apiSecret);
  }
}
