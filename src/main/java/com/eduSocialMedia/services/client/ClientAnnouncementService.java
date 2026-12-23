package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.announcements.ActiveAnnouncementDto;

public interface ClientAnnouncementService {
  /**
   * At most 3, warnings first.
   */
  ResponseEntity<ResponseDto<List<ActiveAnnouncementDto>>> findActive();
}
