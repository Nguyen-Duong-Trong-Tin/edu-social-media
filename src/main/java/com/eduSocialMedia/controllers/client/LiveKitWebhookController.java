package com.eduSocialMedia.controllers.client;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.PublicApi;
import com.eduSocialMedia.services.MeetingWebhookService;

import io.livekit.server.WebhookReceiver;
import livekit.LivekitWebhook.WebhookEvent;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/v1/livekit")
public class LiveKitWebhookController {
  private final WebhookReceiver webhookReceiver;
  private final MeetingWebhookService meetingWebhookService;

  LiveKitWebhookController(WebhookReceiver webhookReceiver, MeetingWebhookService meetingWebhookService) {
    this.webhookReceiver = webhookReceiver;
    this.meetingWebhookService = meetingWebhookService;
  }

  // Public because LiveKit has no user token: the signature in the Authorization header is checked instead
  @PostMapping("/webhook")
  @PublicApi
  public ResponseEntity<Void> receive(@RequestBody String body,
      @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
    WebhookEvent event;
    try {
      event = this.webhookReceiver.receive(body, authHeader);
    } catch (Exception ex) {
      log.warn("Rejected a LiveKit webhook: {}", ex.toString());
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    try {
      this.meetingWebhookService.handle(event);
      return ResponseEntity.ok().build();
    } catch (Exception ex) {
      // LiveKit sends the event again after an error
      log.error("Could not handle LiveKit event {} ({})", event.getEvent(), event.getId(), ex);
      return ResponseEntity.internalServerError().build();
    }
  }
}
