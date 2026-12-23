package com.eduSocialMedia.services.admin;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupMembers.AdminGroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberCreateDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberFindDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;

public interface AdminGroupMemberService {
  ResponseEntity<ResponseDto<List<GroupMemberResponseDto>>> find(Long groupId);

  ResponseEntity<ResponseDto<GroupMemberResponseDto>> create(Long groupId, GroupMemberCreateDto createDto);

  ResponseEntity<ResponseDto<GroupMemberResponseDto>> update(Long groupId, Long userId,
      GroupMemberUpdateDto updateDto);

  ResponseEntity<ResponseDto<Object>> delete(Long groupId, Long userId);

  ResponseEntity<ResponseDto<ResponseSpecification<AdminGroupMemberResponseDto>>> findPage(Long groupId,
      GroupMemberFindDto query, Pageable pageable);

  /** Lets in somebody who asked to join. */
  ResponseEntity<ResponseDto<GroupMemberResponseDto>> approve(Long groupId, Long userId);
}
