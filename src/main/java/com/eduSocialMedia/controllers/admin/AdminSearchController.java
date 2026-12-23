package com.eduSocialMedia.controllers.admin;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.search.SearchResultDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminSearchService;

@RestController
@RequestMapping("/v1/admin/search")
public class AdminSearchController {
  private final AdminSearchService searchService;

  AdminSearchController(AdminSearchService searchService) {
    this.searchService = searchService;
  }

  // No permission: the service leaves out what the account may not see
  @GetMapping
  @Auth({ AuthTypeEnum.ACCOUNT })
  public ResponseEntity<ResponseDto<List<SearchResultDto>>> search(@RequestParam(required = false) String q) {
    return this.searchService.search(q);
  }
}
