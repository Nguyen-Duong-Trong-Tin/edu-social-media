package com.eduSocialMedia.utils;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.dtos.auth.TemporaryPasswordResponseDto;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Temporary passwords made for somebody, and changes of one's own password.
 */
@Component
public class PasswordUtil {
  private static final int TEMPORARY_LENGTH = 12;
  // Without 0, O, 1, l and I, which are easily confused when read aloud or copied by hand
  private static final String TEMPORARY_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
  private static final int MIN_LENGTH = 8;
  // BCrypt refuses longer ones
  private static final int MAX_BYTES = 72;

  private final SecureRandom random = new SecureRandom();
  private final PasswordEncoder passwordEncoder;
  private final LoginAttemptUtil loginAttemptUtil;
  private final HttpServletRequest request;

  public PasswordUtil(PasswordEncoder passwordEncoder, LoginAttemptUtil loginAttemptUtil, HttpServletRequest request) {
    this.passwordEncoder = passwordEncoder;
    this.loginAttemptUtil = loginAttemptUtil;
    this.request = request;
  }

  public String newTemporaryPassword() {
    return this.random.ints(TEMPORARY_LENGTH, 0, TEMPORARY_CHARS.length())
        .collect(StringBuilder::new, (text, index) -> text.append(TEMPORARY_CHARS.charAt(index)),
            StringBuilder::append)
        .toString();
  }

  public String encode(String password) {
    return this.passwordEncoder.encode(password);
  }

  /**
   * What is wrong with the change, or null. Wrong current passwords count as failed logins, so that a stolen session
   * cannot be used to guess the password.
   *
   * @param scope one of the scopes of LoginAttemptUtil
   */
  public <T> ResponseEntity<ResponseDto<T>> checkChange(String scope, String loginName, String currentHash,
      ChangePasswordDto dto) {
    String attemptKey = this.loginAttemptUtil.loginKey(scope, this.request.getRemoteAddr(), loginName);
    if (this.loginAttemptUtil.getLoginBlockedFor(attemptKey) != null) {
      return ResponseDto.tooManyRequests(List.of("TOO_MANY_REQUESTS"));
    }
    if (!this.passwordEncoder.matches(dto.getCurrentPassword(), currentHash)) {
      this.loginAttemptUtil.recordLoginFailure(attemptKey);
      return ResponseDto.badRequest(List.of("WRONG_CURRENT_PASSWORD"));
    }
    this.loginAttemptUtil.resetLogin(attemptKey);

    if (dto.getNewPassword().length() < MIN_LENGTH) {
      return ResponseDto.badRequest(List.of("WEAK_PASSWORD"));
    }
    if (dto.getNewPassword().getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
      return ResponseDto.badRequest(List.of("New password is too long"));
    }
    return null;
  }

  /** The response that shows a temporary password, the only time it is shown. */
  public static ResponseEntity<ResponseDto<TemporaryPasswordResponseDto>> toResponse(String temporaryPassword) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore())
        .body(ResponseDto.success(new TemporaryPasswordResponseDto(temporaryPassword)).getBody());
  }
}
