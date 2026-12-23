package com.eduSocialMedia.controllers.client;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.announcements.ActiveAnnouncementDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.client.ClientAnnouncementService;

@RestController
@RequestMapping("/v1/announcements")
public class ClientAnnouncementController {
  private final ClientAnnouncementService announcementService;

  ClientAnnouncementController(ClientAnnouncementService announcementService) {
    this.announcementService = announcementService;
  }

  @GetMapping("/active")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<List<ActiveAnnouncementDto>>> findActive() {
    return this.announcementService.findActive();
  }
}
