package com.eduSocialMedia.services.admin;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.search.SearchResultDto;

public interface AdminSearchService {
  /**
   * At most 5 users, then 5 groups, then 5 meetings, of the kinds the account may see. None for less than 2 characters.
   */
  ResponseEntity<ResponseDto<List<SearchResultDto>>> search(String q);
}
