package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.reports.ReportCountDto;
import com.eduSocialMedia.dtos.reports.ReportDetailDto;
import com.eduSocialMedia.dtos.reports.ReportHandleDto;
import com.eduSocialMedia.dtos.reports.ReportQueueItemDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;
import com.eduSocialMedia.services.admin.AdminReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/reports")
public class AdminReportController {
  private final AdminReportService reportService;

  AdminReportController(AdminReportService reportService) {
    this.reportService = reportService;
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_ABUSE_REPORTS)
  public ResponseEntity<ResponseDto<ResponseSpecification<ReportQueueItemDto>>> findQueue(
      @RequestParam(defaultValue = "OPEN") ReportStatusEnum status,
      @RequestParam(required = false) ReportTargetEnum targetType,
      @RequestParam(required = false) Long ownerId, Pageable pageable) {
    return this.reportService.findQueue(status, targetType, ownerId, pageable);
  }

  @GetMapping("/open-count")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_ABUSE_REPORTS)
  public ResponseEntity<ResponseDto<ReportCountDto>> countOpen() {
    return this.reportService.countOpen();
  }

  @GetMapping("/{targetType}/{targetId}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_ABUSE_REPORTS)
  public ResponseEntity<ResponseDto<ReportDetailDto>> findDetail(@PathVariable ReportTargetEnum targetType,
      @PathVariable Long targetId) {
    return this.reportService.findDetail(targetType, targetId);
  }

  // The service also asks for the permission of the action
  @PostMapping("/{targetType}/{targetId}/handle")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.HANDLE_ABUSE_REPORTS)
  public ResponseEntity<ResponseDto<Object>> handle(@PathVariable ReportTargetEnum targetType,
      @PathVariable Long targetId, @Valid @RequestBody ReportHandleDto handleDto) {
    return this.reportService.handle(targetType, targetId, handleDto);
  }
}
