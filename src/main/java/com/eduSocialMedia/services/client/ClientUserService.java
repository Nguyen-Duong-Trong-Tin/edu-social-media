package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.dtos.users.UserProfileResponseDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.dtos.users.UserUploadDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientUserService {
  ResponseEntity<ResponseDto<UserResponseDto>> create(UserCreateDto userCreateDto);

  ResponseEntity<ResponseDto<UserResponseDto>> upload(UserUploadDto userUploadDto, MultipartFile file);

  ResponseEntity<ResponseDto<UserResponseDto>> update(Long id, UserUpdateDto userUpdateDto);

  ResponseEntity<ResponseDto<Object>> delete(Long id);

  ResponseEntity<ResponseDto<ResponseSpecification<UserResponseDto>>> find(UserFindDto query, Pageable pageable);

  ResponseEntity<ResponseDto<UserResponseDto>> findById(Long id);

  ResponseEntity<ResponseDto<List<UserBriefResponseDto>>> search(String q, Integer limit, UserEntity me);

  ResponseEntity<ResponseDto<UserProfileResponseDto>> findProfile(String slug, UserEntity me);

  /** Logs the user out everywhere when it succeeds. */
  ResponseEntity<ResponseDto<Object>> changePassword(ChangePasswordDto dto, UserEntity me);
}
