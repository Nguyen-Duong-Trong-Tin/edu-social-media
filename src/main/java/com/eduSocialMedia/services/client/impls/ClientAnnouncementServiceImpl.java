package com.eduSocialMedia.services.client.impls;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.announcements.ActiveAnnouncementDto;
import com.eduSocialMedia.services.client.ClientAnnouncementService;
import com.eduSocialMedia.utils.ActiveAnnouncementUtil;

@Service
public class ClientAnnouncementServiceImpl implements ClientAnnouncementService {
  private final ActiveAnnouncementUtil activeAnnouncementUtil;

  ClientAnnouncementServiceImpl(ActiveAnnouncementUtil activeAnnouncementUtil) {
    this.activeAnnouncementUtil = activeAnnouncementUtil;
  }

  @Override
  public ResponseEntity<ResponseDto<List<ActiveAnnouncementDto>>> findActive() {
    return ResponseDto.success(this.activeAnnouncementUtil.get());
  }
}
