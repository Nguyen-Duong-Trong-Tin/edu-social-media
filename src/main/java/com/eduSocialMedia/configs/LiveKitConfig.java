package com.eduSocialMedia.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.livekit.server.EgressServiceClient;
import io.livekit.server.RoomServiceClient;
import io.livekit.server.WebhookReceiver;
import livekit.LivekitEgress.S3Upload;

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
  public EgressServiceClient egressServiceClient() {
    return EgressServiceClient.createClient(apiUrl, apiKey, apiSecret);
  }

  /**
   * Where the recorder uploads its files. It reaches the storage under another address than the backend.
   */
  @Bean
  public S3Upload egressUpload(@Value("${storage.s3.egress_endpoint}") String endpoint,
      @Value("${storage.s3.region}") String region, @Value("${storage.s3.bucket}") String bucket,
      @Value("${storage.s3.access_key}") String accessKey, @Value("${storage.s3.secret_key}") String secretKey,
      @Value("${storage.s3.force_path_style}") boolean forcePathStyle) {
    return S3Upload.newBuilder()
        .setEndpoint(endpoint)
        .setRegion(region)
        .setBucket(bucket)
        .setAccessKey(accessKey)
        .setSecret(secretKey)
        .setForcePathStyle(forcePathStyle)
        .build();
  }

  @Bean
  public WebhookReceiver webhookReceiver() {
    return new WebhookReceiver(apiKey, apiSecret);
  }
}
