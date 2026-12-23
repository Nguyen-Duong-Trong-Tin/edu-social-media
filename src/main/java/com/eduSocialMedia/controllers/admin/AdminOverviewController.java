package com.eduSocialMedia.controllers.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.overview.OverviewDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminOverviewService;

@RestController
@RequestMapping("/v1/admin/overview")
public class AdminOverviewController {
  private final AdminOverviewService overviewService;

  AdminOverviewController(AdminOverviewService overviewService) {
    this.overviewService = overviewService;
  }

  // No permission: the service leaves out what the account may not see
  @GetMapping
  @Auth({ AuthTypeEnum.ACCOUNT })
  public ResponseEntity<ResponseDto<OverviewDto>> find(@RequestParam(defaultValue = "30") int days) {
    return this.overviewService.find(days);
  }
}
