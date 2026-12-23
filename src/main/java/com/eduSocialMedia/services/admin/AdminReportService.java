package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.reports.ReportCountDto;
import com.eduSocialMedia.dtos.reports.ReportDetailDto;
import com.eduSocialMedia.dtos.reports.ReportHandleDto;
import com.eduSocialMedia.dtos.reports.ReportQueueItemDto;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;

public interface AdminReportService {
  /**
   * One item per target, not per report.
   *
   * @param targetType null for any
   * @param ownerId null for any, otherwise only what is about this user or one of the user's articles
   */
  ResponseEntity<ResponseDto<ResponseSpecification<ReportQueueItemDto>>> findQueue(ReportStatusEnum status,
      ReportTargetEnum targetType, Long ownerId, Pageable pageable);

  ResponseEntity<ResponseDto<ReportCountDto>> countOpen();

  ResponseEntity<ResponseDto<ReportDetailDto>> findDetail(ReportTargetEnum targetType, Long targetId);

  /** Does the action and closes every open report about the target, or changes nothing. */
  ResponseEntity<ResponseDto<Object>> handle(ReportTargetEnum targetType, Long targetId, ReportHandleDto handleDto);
}
