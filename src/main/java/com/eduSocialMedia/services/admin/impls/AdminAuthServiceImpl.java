package com.eduSocialMedia.services.admin.impls;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.AccountConverter;
import com.eduSocialMedia.converters.UserConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountMeResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountProfileUpdateDto;
import com.eduSocialMedia.dtos.auth.AuthLoginDto;
import com.eduSocialMedia.dtos.auth.AuthLoginResponseDto;
import com.eduSocialMedia.dtos.auth.AuthRefreshTokenDto;
import com.eduSocialMedia.dtos.auth.AuthRefreshTokenResponseDto;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminAuthService;
import com.eduSocialMedia.utils.AuditChanges;
import com.eduSocialMedia.utils.CurrentAccountUtil;
import com.eduSocialMedia.utils.JwtUtil;
import com.eduSocialMedia.utils.LoginAttemptUtil;
import com.eduSocialMedia.utils.PasswordUtil;
import com.eduSocialMedia.utils.PermissionUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;

import jakarta.servlet.http.HttpServletRequest;

@Service("adminAuthServiceImpl")
public class AdminAuthServiceImpl implements AdminAuthService {
  private final HttpServletRequest request;
  private final AccountConverter accountConverter;
  private final PasswordEncoder passwordEncoder;
  private final JwtUtil jwtUtil;
  private final AccountRepository accountRepository;
  private final TokenVersionUtil tokenVersionUtil;
  private final PermissionUtil permissionUtil;
  private final LoginAttemptUtil loginAttemptUtil;
  private final CurrentAccountUtil currentAccountUtil;
  private final AuditLogService auditLogService;
  private final PasswordUtil passwordUtil;

  AdminAuthServiceImpl(HttpServletRequest request, AccountConverter accountConverter, UserConverter userConverter,
      PasswordEncoder passwordEncoder, JwtUtil jwtUtil, AccountRepository accountRepository,
      UserRepository userRepository, TokenVersionUtil tokenVersionUtil, PermissionUtil permissionUtil,
      LoginAttemptUtil loginAttemptUtil, CurrentAccountUtil currentAccountUtil, AuditLogService auditLogService,
      PasswordUtil passwordUtil) {
    this.request = request;
    this.accountConverter = accountConverter;
    this.passwordEncoder = passwordEncoder;
    this.jwtUtil = jwtUtil;
    this.accountRepository = accountRepository;
    this.tokenVersionUtil = tokenVersionUtil;
    this.permissionUtil = permissionUtil;
    this.loginAttemptUtil = loginAttemptUtil;
    this.currentAccountUtil = currentAccountUtil;
    this.auditLogService = auditLogService;
    this.passwordUtil = passwordUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<AuthLoginResponseDto>> login(AuthLoginDto authLoginDto) {
    String attemptKey = this.loginAttemptUtil.loginKey(LoginAttemptUtil.ACCOUNT_SCOPE, request.getRemoteAddr(),
        authLoginDto.getUserName());
    Duration blockedFor = this.loginAttemptUtil.getLoginBlockedFor(attemptKey);
    if (blockedFor != null) {
      return ResponseDto.tooManyRequests(List.of("Too many failed login attempts. Try again in "
          + LoginAttemptUtil.minutesLeft(blockedFor) + " minutes"));
    }

    AccountEntity accountEntity = this.accountRepository
        .findByUserNameAndIsDeletedFalseAndIsActiveTrue(authLoginDto.getUserName()).orElse(null);
    if (accountEntity == null) {
      this.loginAttemptUtil.recordLoginFailure(attemptKey);
      return ResponseDto.badRequest(List.of("User name or password is incorrect"));
    }

    boolean isPasswordMatch = this.passwordEncoder.matches(authLoginDto.getPassword(), accountEntity.getPassword());
    if (!isPasswordMatch) {
      this.loginAttemptUtil.recordLoginFailure(attemptKey);
      return ResponseDto.badRequest(List.of("User name or password is incorrect"));
    }

    this.loginAttemptUtil.resetLogin(attemptKey);

    String accessToken = this.jwtUtil.generateTokenAC(accountEntity.getUserName(), AuthTypeEnum.ACCOUNT.name(),
        accountEntity.getTokenVersion());
    String refreshToken = this.jwtUtil.generateTokenRF(accountEntity.getUserName(), AuthTypeEnum.ACCOUNT.name(),
        accountEntity.getTokenVersion());

    AuthLoginResponseDto authLoginResponseDto = AuthLoginResponseDto.builder()
        .accessToken(accessToken)
        .refreshToken(refreshToken)
        .build();
    authLoginResponseDto.setAccount(this.accountConverter.toAccountResponseDto(accountEntity));
    return ResponseDto.success(authLoginResponseDto);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<AuthRefreshTokenResponseDto>> refreshToken(
      AuthRefreshTokenDto authRefreshTokenDto) {
    String accessToken = authRefreshTokenDto.getAccessToken();
    String refreshToken = authRefreshTokenDto.getRefreshToken();

    Map<String, Object> validationStatusAC = jwtUtil.validateAndExtractAC(accessToken);
    if ("invalid".equals(validationStatusAC.get("status"))) {
      return ResponseDto.unauthorized();
    }

    Map<String, Object> validationStatusRF = jwtUtil.validateAndExtractRF(refreshToken);
    if (!"success".equals(validationStatusRF.get("status"))) {
      return ResponseDto.unauthorized();
    }

    @SuppressWarnings("unchecked")
    Map<String, String> data = (Map<String, String>) validationStatusRF.get("data");

    String newAccessToken = this.jwtUtil.generateTokenAC(data.get("email"), data.get("role"),
        Integer.valueOf(data.get("ver")));
    return ResponseDto.success(AuthRefreshTokenResponseDto.builder()
        .accessToken(newAccessToken)
        .build());
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<AccountMeResponseDto>> me() {
    String authHeader = request.getHeader("Authorization");
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      return ResponseDto.unauthorized();
    }
    String accessToken = authHeader.substring(7);

    Map<String, Object> validationStatusAC = jwtUtil.validateAndExtractAC(accessToken);
    if (!"success".equals(validationStatusAC.get("status"))) {
      return ResponseDto.unauthorized();
    }

    @SuppressWarnings("unchecked")
    Map<String, String> userData = (Map<String, String>) validationStatusAC.get("data");
    String userName = userData.get("email");

    AccountEntity accountEntity = this.accountRepository.findByUserName(userName).orElse(null);
    if (accountEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    return ResponseDto.success(this.accountConverter.toAccountMeResponseDto(accountEntity,
        this.permissionUtil.getAccountPermissionCodes(userName)));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<Boolean>> verifyToken() {
    String authHeader = request.getHeader("Authorization");
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      return ResponseDto.unauthorized();
    }
    String accessToken = authHeader.substring(7);

    Map<String, Object> validationStatusAC = jwtUtil.validateAndExtractAC(accessToken);
    if (!"success".equals(validationStatusAC.get("status"))) {
      return ResponseDto.unauthorized();
    }

    return ResponseDto.success(true);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> logout() {
    String authHeader = request.getHeader("Authorization");
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      return ResponseDto.unauthorized();
    }
    String accessToken = authHeader.substring(7);

    Map<String, Object> validationStatusAC = jwtUtil.validateAndExtractAC(accessToken);
    if (!"success".equals(validationStatusAC.get("status"))) {
      return ResponseDto.unauthorized();
    }

    @SuppressWarnings("unchecked")
    Map<String, String> userData = (Map<String, String>) validationStatusAC.get("data");
    this.tokenVersionUtil.revokeTokens(userData.get("email"), userData.get("role"));

    return ResponseDto.success(null);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AccountMeResponseDto>> updateProfile(AccountProfileUpdateDto dto) {
    AccountEntity account = this.currentAccountUtil.get();
    AuditChanges changes = AuditChanges.between(dto, account);
    account.setFullName(dto.getFullName().trim());
    this.accountRepository.save(account);
    this.auditLogService.recordUpdate(AuditTargetEnum.ACCOUNT, account.getId(), account.getFullName(), changes);

    return ResponseDto.success(this.accountConverter.toAccountMeResponseDto(account,
        this.permissionUtil.getAccountPermissionCodes(account.getUserName())));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> changePassword(ChangePasswordDto dto) {
    AccountEntity account = this.currentAccountUtil.get();
    ResponseEntity<ResponseDto<Object>> error = this.passwordUtil.checkChange(LoginAttemptUtil.ACCOUNT_SCOPE,
        account.getUserName(), account.getPassword(), dto);
    if (error != null) {
      return error;
    }

    account.setPassword(this.passwordUtil.encode(dto.getNewPassword()));
    this.tokenVersionUtil.revokeTokens(account);
    this.auditLogService.record(AuditActionEnum.UPDATE, AuditTargetEnum.ACCOUNT, account.getId(),
        account.getFullName(), "password");
    return ResponseDto.success(null);
  }
}
