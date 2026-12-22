package com.eduSocialMedia.services.impls;

import java.time.Duration;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;
import com.eduSocialMedia.exceptions.StorageException;
import com.eduSocialMedia.services.StorageService;
import com.eduSocialMedia.utils.MeetingTimeUtil;

import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

@Slf4j
@Service
public class StorageServiceImpl implements StorageService {
  private final S3Client s3Client;
  private final S3Presigner s3Presigner;
  private final MeetingTimeUtil meetingTimeUtil;
  private final String bucket;
  private final boolean autoCreateBucket;

  StorageServiceImpl(S3Client s3Client, S3Presigner s3Presigner, MeetingTimeUtil meetingTimeUtil,
      @Value("${storage.s3.bucket}") String bucket,
      @Value("${storage.s3.auto_create_bucket}") boolean autoCreateBucket) {
    this.s3Client = s3Client;
    this.s3Presigner = s3Presigner;
    this.meetingTimeUtil = meetingTimeUtil;
    this.bucket = bucket;
    this.autoCreateBucket = autoCreateBucket;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void prepareBucket() {
    if (this.autoCreateBucket) {
      ensureBucket();
    }
  }

  @Override
  public void ensureBucket() {
    try {
      try {
        this.s3Client.headBucket(request -> request.bucket(this.bucket));
      } catch (NoSuchBucketException ex) {
        this.s3Client.createBucket(request -> request.bucket(this.bucket));
        log.info("Created the storage bucket {}", this.bucket);
      }
    } catch (SdkException ex) {
      log.warn("Storage check failed, meetings cannot be recorded until it passes: {}", ex.getMessage());
    }
  }

  @Override
  public PlaybackUrlResponseDto presignGet(String key, Duration ttl, String downloadFileNameOrNull) {
    PresignedGetObjectRequest presigned = call("sign a link to", key,
        () -> this.s3Presigner.presignGetObject(presign -> presign
            .signatureDuration(ttl)
            .getObjectRequest(get -> {
              get.bucket(this.bucket).key(key);
              if (downloadFileNameOrNull != null) {
                get.responseContentDisposition(
                    ContentDisposition.attachment().filename(downloadFileNameOrNull).build().toString());
              }
            })));
    return PlaybackUrlResponseDto.builder()
        .url(presigned.url().toString())
        .expiresAt(this.meetingTimeUtil.fromEpoch(presigned.expiration().getEpochSecond()))
        .build();
  }

  @Override
  public void delete(String key) {
    call("delete", key, () -> this.s3Client.deleteObject(request -> request.bucket(this.bucket).key(key)));
  }

  @Override
  public boolean exists(String key) {
    return call("find", key, () -> {
      try {
        this.s3Client.headObject(request -> request.bucket(this.bucket).key(key));
        return true;
      } catch (NoSuchKeyException ex) {
        return false;
      }
    });
  }

  @Override
  public byte[] read(String key) {
    return call("read", key,
        () -> this.s3Client.getObjectAsBytes(request -> request.bucket(this.bucket).key(key)).asByteArray());
  }

  private static <T> T call(String action, String key, Supplier<T> request) {
    try {
      return request.get();
    } catch (SdkException ex) {
      throw new StorageException("Could not " + action + " " + key + ": " + ex.getMessage(), ex);
    }
  }
}
