package com.eduSocialMedia.services;

public interface MailService {
  /**
   * Sends in the background. A failure is only logged.
   *
   * @param icsContentOrNull calendar file to attach
   * @param icsMethodOrNull its METHOD: REQUEST or CANCEL
   */
  void sendHtml(String to, String subject, String html, String icsContentOrNull, String icsMethodOrNull);
}
