package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.dtos.users.UserGroupResponseDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.dtos.users.UserSummaryDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.dtos.users.UserUploadDto;

public interface AdminUserService {
  ResponseEntity<ResponseDto<UserResponseDto>> create(UserCreateDto userCreateDto);

  ResponseEntity<ResponseDto<UserResponseDto>> upload(UserUploadDto userUploadDto, MultipartFile file);

  ResponseEntity<ResponseDto<UserResponseDto>> update(Long id, UserUpdateDto userUpdateDto);

  ResponseEntity<ResponseDto<Object>> delete(Long id);

  ResponseEntity<ResponseDto<ResponseSpecification<AdminUserResponseDto>>> find(UserFindDto query, Pageable pageable);

  ResponseEntity<ResponseDto<AdminUserResponseDto>> findById(Long id);

  ResponseEntity<ResponseDto<UserSummaryDto>> findSummary(Long id);

  ResponseEntity<ResponseDto<ResponseSpecification<UserGroupResponseDto>>> findGroups(Long id, Pageable pageable);

  /** CSV with what find() returns, without its pages. Too many rows are cut, see the X-Truncated header. */
  ResponseEntity<byte[]> export(UserFindDto query, Pageable pageable);
}
