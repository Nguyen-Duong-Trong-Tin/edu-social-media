package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientGroupMemberService {
  ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(Long groupId, UserEntity me);

  ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(Long groupId, GroupMemberCreateDto createDto,
      UserEntity me);

  ResponseEntity<ResponseDto<GroupMemberResponseDto>> update(Long groupId, Long userId,
      GroupMemberUpdateDto updateDto, UserEntity me);

  ResponseEntity<ResponseDto<Object>> delete(Long groupId, Long userId, UserEntity me);
}
