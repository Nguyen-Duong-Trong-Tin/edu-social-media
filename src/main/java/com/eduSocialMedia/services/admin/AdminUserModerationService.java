package com.eduSocialMedia.services.admin;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.BulkResultDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.auth.TemporaryPasswordResponseDto;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserBulkDto;
import com.eduSocialMedia.dtos.users.UserLockDto;

/**
 * What an admin does to the account of a user.
 */
public interface AdminUserModerationService {
  ResponseEntity<ResponseDto<AdminUserResponseDto>> lock(Long id, UserLockDto dto);

  ResponseEntity<ResponseDto<AdminUserResponseDto>> unlock(Long id);

  ResponseEntity<ResponseDto<Object>> forceLogout(Long id);

  ResponseEntity<ResponseDto<TemporaryPasswordResponseDto>> resetPassword(Long id);

  /** Checks the permission of the action too, because it depends on the body. */
  ResponseEntity<ResponseDto<BulkResultDto>> bulk(UserBulkDto dto);
}
