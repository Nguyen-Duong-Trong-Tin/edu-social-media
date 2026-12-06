package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;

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
}
