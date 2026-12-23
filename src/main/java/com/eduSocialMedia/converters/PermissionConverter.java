package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.permissions.PermissionResponseDto;
import com.eduSocialMedia.repositories.entities.PermissionEntity;

@Component
public class PermissionConverter {
  private final ModelMapper modelMapper;

  PermissionConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public PermissionResponseDto toPermissionResponseDto(PermissionEntity permissionEntity) {
    return this.modelMapper.map(permissionEntity, PermissionResponseDto.class);
  }
}
