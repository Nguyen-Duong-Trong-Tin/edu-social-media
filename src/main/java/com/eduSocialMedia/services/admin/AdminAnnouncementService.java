package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.announcements.AnnouncementFindDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementResponseDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementSaveDto;

public interface AdminAnnouncementService {
  ResponseEntity<ResponseDto<AnnouncementResponseDto>> create(AnnouncementSaveDto saveDto);

  /**
   * Replaces everything: without an end time, the announcement no longer ends.
   */
  ResponseEntity<ResponseDto<AnnouncementResponseDto>> update(Long id, AnnouncementSaveDto saveDto);

  ResponseEntity<ResponseDto<Object>> delete(Long id);

  ResponseEntity<ResponseDto<ResponseSpecification<AnnouncementResponseDto>>> find(AnnouncementFindDto query,
      Pageable pageable);

  ResponseEntity<ResponseDto<AnnouncementResponseDto>> findById(Long id);
}
