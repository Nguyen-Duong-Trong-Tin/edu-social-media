package com.eduSocialMedia.controllers.client;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.reports.ReportCreateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/reports")
public class ClientReportController {
  private final ClientReportService reportService;

  ClientReportController(ClientReportService reportService) {
    this.reportService = reportService;
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> create(@Valid @RequestBody ReportCreateDto createDto,
      @CurrentUser UserEntity me) {
    return this.reportService.create(createDto, me);
  }
}
