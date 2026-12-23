package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.groupMembers.AdminGroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

@Component
public class GroupMemberConverter {
  private final ModelMapper modelMapper;

  GroupMemberConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public GroupMemberResponseDto toGroupMemberResponseDto(GroupMemberEntity entity) {
    GroupMemberResponseDto responseDto = this.modelMapper.map(entity, GroupMemberResponseDto.class);
    responseDto.setGroupId(entity.getGroup().getId());
    responseDto.setUserId(entity.getUser().getId());
    responseDto.setUserFullName(entity.getUser().getFullName());
    return responseDto;
  }

  public AdminGroupMemberResponseDto toAdminGroupMemberResponseDto(GroupMemberEntity entity) {
    UserEntity user = entity.getUser();
    return AdminGroupMemberResponseDto.builder().groupId(entity.getGroup().getId()).userId(user.getId())
        .userFullName(user.getFullName()).userSlug(user.getSlug()).userEmail(user.getEmail())
        .userAvatar(user.getAvatar()).role(entity.getRole()).status(entity.getStatus())
        .joinedAt(entity.getCreatedAt()).build();
  }
}
