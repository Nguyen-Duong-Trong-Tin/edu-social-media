package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.auditLogs.AuditLogResponseDto;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;

@Component
public class AuditLogConverter {
  private final ModelMapper modelMapper;

  AuditLogConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public AuditLogResponseDto toAuditLogResponseDto(AdminAuditLogEntity entity) {
    return this.modelMapper.map(entity, AuditLogResponseDto.class);
  }
}
