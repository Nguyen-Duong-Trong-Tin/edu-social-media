package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.userArticles.ClientUserArticleCreateDto;
import com.eduSocialMedia.dtos.userArticles.ClientUserArticleUpdateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleCreateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleResponseDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleUpdateDto;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;

@Component
public class UserArticleConverter {
  private final ModelMapper modelMapper;

  UserArticleConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public UserArticleEntity toUserArticleEntity(UserArticleCreateDto createDto) {
    return this.modelMapper.map(createDto, UserArticleEntity.class);
  }

  public UserArticleEntity toUserArticleEntity(ClientUserArticleCreateDto createDto) {
    return this.modelMapper.map(createDto, UserArticleEntity.class);
  }

  public UserArticleResponseDto toUserArticleResponseDto(UserArticleEntity entity) {
    UserArticleResponseDto responseDto = this.modelMapper.map(entity, UserArticleResponseDto.class);
    if (entity.getUser() != null) {
      responseDto.setUserId(entity.getUser().getId());
      responseDto.setUserFullName(entity.getUser().getFullName());
    }
    return responseDto;
  }

  public UserArticleEntity copyToUserArticleEntity(UserArticleUpdateDto updateDto, UserArticleEntity entity) {
    this.modelMapper.map(updateDto, entity);
    return entity;
  }

  public UserArticleEntity copyToUserArticleEntity(ClientUserArticleUpdateDto updateDto, UserArticleEntity entity) {
    this.modelMapper.map(updateDto, entity);
    return entity;
  }
}
