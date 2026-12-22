package com.eduSocialMedia.configs;

import java.net.URI;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class StorageConfig {
  private final String endpoint;
  private final Region region;
  private final StaticCredentialsProvider credentials;
  private final boolean forcePathStyle;

  StorageConfig(@Value("${storage.s3.endpoint}") String endpoint, @Value("${storage.s3.region}") String region,
      @Value("${storage.s3.access_key}") String accessKey, @Value("${storage.s3.secret_key}") String secretKey,
      @Value("${storage.s3.force_path_style}") boolean forcePathStyle) {
    this.endpoint = endpoint;
    this.region = Region.of(region);
    this.credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
    this.forcePathStyle = forcePathStyle;
  }

  @Bean
  public S3Client s3Client() {
    S3ClientBuilder builder = S3Client.builder()
        .region(this.region)
        .credentialsProvider(this.credentials)
        .forcePathStyle(this.forcePathStyle)
        .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(15)));
    if (!this.endpoint.isBlank()) {
      builder.endpointOverride(URI.create(this.endpoint));
    }
    return builder.build();
  }

  // Signs links without calling the storage
  @Bean
  public S3Presigner s3Presigner() {
    S3Presigner.Builder builder = S3Presigner.builder()
        .region(this.region)
        .credentialsProvider(this.credentials)
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(this.forcePathStyle).build());
    if (!this.endpoint.isBlank()) {
      builder.endpointOverride(URI.create(this.endpoint));
    }
    return builder.build();
  }
}
