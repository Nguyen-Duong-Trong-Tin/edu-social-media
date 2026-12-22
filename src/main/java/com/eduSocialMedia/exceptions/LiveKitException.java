package com.eduSocialMedia.exceptions;

/**
 * A call to the LiveKit server API failed: network error or error response.
 * GlobalExceptionHandler turns it into HTTP 503 with the code LIVEKIT_UNAVAILABLE.
 */
public class LiveKitException extends RuntimeException {
  public LiveKitException(String message) {
    super(message);
  }

  public LiveKitException(String message, Throwable cause) {
    super(message, cause);
  }
}
