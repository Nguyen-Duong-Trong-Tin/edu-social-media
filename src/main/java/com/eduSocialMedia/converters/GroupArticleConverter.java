package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.groupArticles.GroupArticleCreateDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleResponseDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleUpdateDto;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;

@Component
public class GroupArticleConverter {
  private final ModelMapper modelMapper;

  GroupArticleConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public GroupArticleEntity toGroupArticleEntity(GroupArticleCreateDto createDto) {
    return this.modelMapper.map(createDto, GroupArticleEntity.class);
  }

  public GroupArticleResponseDto toGroupArticleResponseDto(GroupArticleEntity entity) {
    GroupArticleResponseDto responseDto = this.modelMapper.map(entity, GroupArticleResponseDto.class);
    if (entity.getGroup() != null) {
      responseDto.setGroupId(entity.getGroup().getId());
      responseDto.setGroupName(entity.getGroup().getName());
    }
    if (entity.getAuthor() != null) {
      responseDto.setAuthorId(entity.getAuthor().getId());
      responseDto.setAuthorFullName(entity.getAuthor().getFullName());
    }
    return responseDto;
  }

  public GroupArticleEntity copyToGroupArticleEntity(GroupArticleUpdateDto updateDto, GroupArticleEntity entity) {
    this.modelMapper.map(updateDto, entity);
    return entity;
  }
}
