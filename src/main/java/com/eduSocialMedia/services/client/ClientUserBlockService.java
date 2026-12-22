package com.eduSocialMedia.services.client;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.blocks.BlockedUserResponseDto;
import com.eduSocialMedia.dtos.blocks.UserBlockCreateDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientUserBlockService {
  ResponseEntity<ResponseDto<ResponseSpecification<BlockedUserResponseDto>>> find(Pageable pageable, UserEntity me);

  ResponseEntity<ResponseDto<Object>> create(UserBlockCreateDto createDto, UserEntity me);

  ResponseEntity<ResponseDto<Object>> delete(Long userId, UserEntity me);
}
