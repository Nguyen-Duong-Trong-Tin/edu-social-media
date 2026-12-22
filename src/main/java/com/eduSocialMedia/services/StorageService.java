package com.eduSocialMedia.services;

import java.time.Duration;

import com.eduSocialMedia.dtos.meetings.PlaybackUrlResponseDto;

/**
 * Files in the private S3 bucket (storage.s3.*). A failed call throws StorageException.
 */
public interface StorageService {
  /**
   * Creates the bucket when it is missing. It only logs when that fails.
   */
  void ensureBucket();

  /**
   * A link anyone can open until it expires. With a file name, browsers download the file instead of showing it.
   */
  PlaybackUrlResponseDto presignGet(String key, Duration ttl, String downloadFileNameOrNull);

  /**
   * Does nothing when the file does not exist.
   */
  void delete(String key);

  boolean exists(String key);

  /**
   * The whole file, held in memory.
   */
  byte[] read(String key);
}
