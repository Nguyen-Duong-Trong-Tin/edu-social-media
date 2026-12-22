package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groups.GroupCreateDto;
import com.eduSocialMedia.dtos.groups.GroupFindDto;
import com.eduSocialMedia.dtos.groups.GroupResponseDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.dtos.groups.MyGroupResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientGroupService {
  ResponseEntity<ResponseDto<GroupResponseDto>> create(GroupCreateDto groupCreateDto, UserEntity me);

  ResponseEntity<ResponseDto<GroupResponseDto>> update(Long id, GroupUpdateDto groupUpdateDto);

  ResponseEntity<ResponseDto<Object>> delete(Long id);

  ResponseEntity<ResponseDto<ResponseSpecification<GroupResponseDto>>> find(GroupFindDto query, Pageable pageable);

  ResponseEntity<ResponseDto<GroupResponseDto>> findById(Long id);

  ResponseEntity<ResponseDto<MyGroupResponseDto>> findBySlug(String slug, UserEntity me);

  ResponseEntity<ResponseDto<List<MyGroupResponseDto>>> findMine(UserEntity me);
}
