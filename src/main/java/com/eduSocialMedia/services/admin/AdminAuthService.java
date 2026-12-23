package com.eduSocialMedia.services.admin;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountMeResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountProfileUpdateDto;
import com.eduSocialMedia.dtos.auth.AuthLoginDto;
import com.eduSocialMedia.dtos.auth.AuthLoginResponseDto;
import com.eduSocialMedia.dtos.auth.AuthRefreshTokenDto;
import com.eduSocialMedia.dtos.auth.AuthRefreshTokenResponseDto;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;

public interface AdminAuthService {
  ResponseEntity<ResponseDto<AuthLoginResponseDto>> login(AuthLoginDto authLoginDto);

  ResponseEntity<ResponseDto<AuthRefreshTokenResponseDto>> refreshToken(AuthRefreshTokenDto authRefreshTokenDto);

  ResponseEntity<ResponseDto<AccountMeResponseDto>> me();

  ResponseEntity<ResponseDto<Boolean>> verifyToken();

  ResponseEntity<ResponseDto<Object>> logout();

  ResponseEntity<ResponseDto<AccountMeResponseDto>> updateProfile(AccountProfileUpdateDto dto);

  /** Logs the account out everywhere when it succeeds. */
  ResponseEntity<ResponseDto<Object>> changePassword(ChangePasswordDto dto);
}
