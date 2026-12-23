package com.eduSocialMedia.services.admin;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.overview.OverviewDto;

public interface AdminOverviewService {
  /**
   * Leaves out, and does not query, what the account may not see.
   *
   * @param days 7, 30 or 90, today included
   */
  ResponseEntity<ResponseDto<OverviewDto>> find(int days);
}
