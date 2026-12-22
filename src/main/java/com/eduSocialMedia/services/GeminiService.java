package com.eduSocialMedia.services;

/**
 * Google Gemini (gemini.*). A failed call throws GeminiException.
 */
public interface GeminiService {
  boolean isConfigured();

  String getModel();

  String generateText(String prompt);

  /**
   * The file is deleted from Google's servers afterwards.
   */
  String generateFromAudio(String prompt, byte[] audio, String mimeType);
}
