package com.eduSocialMedia.exceptions;

/**
 * Gemini is not configured, could not be reached or gave no usable answer.
 */
public class GeminiException extends RuntimeException {
  public GeminiException(String message) {
    super(message);
  }

  public GeminiException(String message, Throwable cause) {
    super(message, cause);
  }
}
