package com.eduSocialMedia.services.client;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.reports.ReportCreateDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientReportService {
  ResponseEntity<ResponseDto<Object>> create(ReportCreateDto createDto, UserEntity me);
}
