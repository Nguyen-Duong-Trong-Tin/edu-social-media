package com.eduSocialMedia.exceptions;

/**
 * A call to the S3 storage failed: network error or error response.
 * GlobalExceptionHandler turns it into HTTP 503 with the code STORAGE_UNAVAILABLE.
 */
public class StorageException extends RuntimeException {
  public StorageException(String message, Throwable cause) {
    super(message, cause);
  }
}
