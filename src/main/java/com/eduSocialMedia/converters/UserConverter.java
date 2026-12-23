package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.auth.AuthRegisterDto;
import com.eduSocialMedia.dtos.auth.AuthRegisterResponseDto;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.dtos.users.UserGroupResponseDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

@Component
public class UserConverter {
  private final ModelMapper modelMapper;

  UserConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public UserEntity toUserEntity(UserCreateDto userCreateDto) {
    return this.modelMapper.map(userCreateDto, UserEntity.class);
  }

  public UserEntity toUserEntity(AuthRegisterDto authRegisterDto) {
    return this.modelMapper.map(authRegisterDto, UserEntity.class);
  }

  public UserResponseDto toUserResponseDto(UserEntity userEntity) {
    return this.modelMapper.map(userEntity, UserResponseDto.class);
  }

  public AdminUserResponseDto toAdminUserResponseDto(UserEntity userEntity, long friendCount) {
    AdminUserResponseDto dto = this.modelMapper.map(userEntity, AdminUserResponseDto.class);
    dto.setFriendCount(friendCount);
    return dto;
  }

  public UserGroupResponseDto toUserGroupDto(GroupMemberEntity member) {
    GroupEntity group = member.getGroup();
    return UserGroupResponseDto.builder().groupId(group.getId()).name(group.getName()).slug(group.getSlug())
        .avatar(group.getAvatar()).isActive(group.getIsActive()).role(member.getRole()).status(member.getStatus())
        .joinedAt(member.getCreatedAt()).build();
  }

  public UserBriefResponseDto toUserBriefResponseDto(UserEntity userEntity) {
    return this.modelMapper.map(userEntity, UserBriefResponseDto.class);
  }

  public AuthRegisterResponseDto toAuthRegisterResponseDto(UserEntity userEntity) {
    return this.modelMapper.map(userEntity, AuthRegisterResponseDto.class);
  }
  
  public UserEntity copyToUserEntity(UserUpdateDto userUpdateDto, UserEntity userEntity) {
    this.modelMapper.map(userUpdateDto, userEntity);
    return userEntity;
  }
}
