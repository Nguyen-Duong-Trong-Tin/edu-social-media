package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.groupTaskSubmissions.ClientGroupTaskSubmissionCreateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.ClientGroupTaskSubmissionUpdateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionCreateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionResponseDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionUpdateDto;
import com.eduSocialMedia.repositories.entities.GroupTaskSubmissionEntity;

@Component
public class GroupTaskSubmissionConverter {
  private final ModelMapper modelMapper;

  GroupTaskSubmissionConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public GroupTaskSubmissionEntity toGroupTaskSubmissionEntity(GroupTaskSubmissionCreateDto createDto) {
    return this.modelMapper.map(createDto, GroupTaskSubmissionEntity.class);
  }

  public GroupTaskSubmissionEntity toGroupTaskSubmissionEntity(ClientGroupTaskSubmissionCreateDto createDto) {
    return this.modelMapper.map(createDto, GroupTaskSubmissionEntity.class);
  }

  public GroupTaskSubmissionResponseDto toGroupTaskSubmissionResponseDto(GroupTaskSubmissionEntity entity) {
    GroupTaskSubmissionResponseDto responseDto = this.modelMapper.map(entity, GroupTaskSubmissionResponseDto.class);
    if (entity.getGroupTask() != null) {
      responseDto.setGroupTaskId(entity.getGroupTask().getId());
    }
    if (entity.getUser() != null) {
      responseDto.setUserId(entity.getUser().getId());
    }
    if (entity.getGradedBy() != null) {
      responseDto.setGradedById(entity.getGradedBy().getId());
    }
    return responseDto;
  }

  public GroupTaskSubmissionEntity copyToGroupTaskSubmissionEntity(GroupTaskSubmissionUpdateDto updateDto, GroupTaskSubmissionEntity entity) {
    this.modelMapper.map(updateDto, entity);
    return entity;
  }

  public GroupTaskSubmissionEntity copyToGroupTaskSubmissionEntity(ClientGroupTaskSubmissionUpdateDto updateDto, GroupTaskSubmissionEntity entity) {
    this.modelMapper.map(updateDto, entity);
    return entity;
  }
}
