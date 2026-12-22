package com.eduSocialMedia.services;

import livekit.LivekitWebhook.WebhookEvent;

public interface MeetingWebhookService {
  /**
   * Applies a LiveKit event. LiveKit may send the same event several times: repeats change nothing.
   */
  void handle(WebhookEvent event);
}
