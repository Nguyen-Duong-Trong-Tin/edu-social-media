package com.eduSocialMedia.services.client.impls;

import com.eduSocialMedia.converters.AccountConverter;
import com.eduSocialMedia.converters.UserConverter;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountResponseDto;
import com.eduSocialMedia.dtos.auth.AuthLoginDto;
import com.eduSocialMedia.dtos.auth.AuthLoginResponseDto;
import com.eduSocialMedia.dtos.auth.AuthRefreshTokenDto;
import com.eduSocialMedia.dtos.auth.AuthRefreshTokenResponseDto;
import com.eduSocialMedia.dtos.auth.AuthRegisterDto;
import com.eduSocialMedia.dtos.auth.AuthRegisterResponseDto;
import com.eduSocialMedia.dtos.auth.AuthUserLoginDto;
import com.eduSocialMedia.dtos.auth.AuthUserLoginResponseDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.UserLockService;
import com.eduSocialMedia.services.client.ClientAuthService;
import com.eduSocialMedia.utils.JwtUtil;
import com.eduSocialMedia.utils.LoginAttemptUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;

import jakarta.servlet.http.HttpServletRequest;

@Service
public class ClientAuthServiceImpl implements ClientAuthService {
  private final HttpServletRequest request;
  private final AccountConverter accountConverter;
  private final UserConverter userConverter;
  private final PasswordEncoder passwordEncoder;
  private final JwtUtil jwtUtil;
  private final AccountRepository accountRepository;
  private final UserRepository userRepository;
  private final TokenVersionUtil tokenVersionUtil;
  private final LoginAttemptUtil loginAttemptUtil;
  private final UserLockService userLockService;

  ClientAuthServiceImpl(HttpServletRequest request, AccountConverter accountConverter, UserConverter userConverter,
      PasswordEncoder passwordEncoder, JwtUtil jwtUtil, AccountRepository accountRepository,
      UserRepository userRepository, TokenVersionUtil tokenVersionUtil, LoginAttemptUtil loginAttemptUtil,
      UserLockService userLockService) {
    this.request = request;
    this.accountConverter = accountConverter;
    this.userConverter = userConverter;
    this.passwordEncoder = passwordEncoder;
    this.jwtUtil = jwtUtil;
    this.accountRepository = accountRepository;
    this.userRepository = userRepository;
    this.tokenVersionUtil = tokenVersionUtil;
    this.loginAttemptUtil = loginAttemptUtil;
    this.userLockService = userLockService;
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

    boolean isMatch = passwordEncoder.matches(authLoginDto.getPassword(), accountEntity.getPassword());
    if (!isMatch) {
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
  @Transactional
  public ResponseEntity<ResponseDto<AuthUserLoginResponseDto>> loginUser(AuthUserLoginDto authUserLoginDto) {
    String attemptKey = this.loginAttemptUtil.loginKey(LoginAttemptUtil.USER_SCOPE, request.getRemoteAddr(),
        authUserLoginDto.getEmail());
    Duration blockedFor = this.loginAttemptUtil.getLoginBlockedFor(attemptKey);
    if (blockedFor != null) {
      return ResponseDto.tooManyRequests(List.of("Too many failed login attempts. Try again in "
          + LoginAttemptUtil.minutesLeft(blockedFor) + " minutes"));
    }

    UserEntity userEntity = this.userRepository
        .findByEmailAndIsDeletedFalse(authUserLoginDto.getEmail()).orElse(null);
    if (userEntity == null) {
      this.loginAttemptUtil.recordLoginFailure(attemptKey);
      return ResponseDto.badRequest(List.of("Email or password is incorrect"));
    }

    boolean isMatch = passwordEncoder.matches(authUserLoginDto.getPassword(), userEntity.getPassword());
    if (!isMatch) {
      this.loginAttemptUtil.recordLoginFailure(attemptKey);
      return ResponseDto.badRequest(List.of("Email or password is incorrect"));
    }

    this.loginAttemptUtil.resetLogin(attemptKey);

    // Only said to who knows the password
    if (!Boolean.TRUE.equals(userEntity.getIsActive())) {
      if (!this.userLockService.unlockExpired(userEntity.getId())) {
        return ResponseDto.forbidden(List.of("USER_LOCKED", Objects.toString(userEntity.getLockedReason(), ""),
            Objects.toString(userEntity.getLockedUntil(), "")));
      }
      userEntity = this.userRepository.findById(userEntity.getId()).orElseThrow();
    }

    String accessToken = this.jwtUtil.generateTokenAC(userEntity.getEmail(), AuthTypeEnum.USER.name(),
        userEntity.getTokenVersion());
    String refreshToken = this.jwtUtil.generateTokenRF(userEntity.getEmail(), AuthTypeEnum.USER.name(),
        userEntity.getTokenVersion());

    AuthUserLoginResponseDto authUserLoginResponseDto = AuthUserLoginResponseDto.builder()
        .accessToken(accessToken)
        .refreshToken(refreshToken)
        .build();
    authUserLoginResponseDto.setUser(this.userConverter.toUserResponseDto(userEntity));
    return ResponseDto.success(authUserLoginResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AuthRegisterResponseDto>> register(AuthRegisterDto authRegisterDto) {
    Duration blockedFor = this.loginAttemptUtil.recordRegistration(request.getRemoteAddr());
    if (blockedFor != null) {
      return ResponseDto.tooManyRequests(List.of("Too many registrations from this address. Try again in "
          + LoginAttemptUtil.minutesLeft(blockedFor) + " minutes"));
    }

    UserEntity userExists = this.userRepository.findByEmail(authRegisterDto.getEmail()).orElse(null);
    if (userExists != null) {
      return ResponseDto.badRequest(List.of("Email already exists"));
    }

    UserEntity userEntity = this.userConverter.toUserEntity(authRegisterDto);
    userEntity.setPassword(this.passwordEncoder.encode(authRegisterDto.getPassword()));
    userEntity.setSlug(generateUniqueSlug(authRegisterDto.getFullName()));
    userEntity.setIsActive(true);
    userEntity.setIsDeleted(false);

    userEntity = this.userRepository.save(userEntity);

    AuthRegisterResponseDto authRegisterResponseDto = this.userConverter.toAuthRegisterResponseDto(userEntity);
    return ResponseDto.created(authRegisterResponseDto);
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
  public ResponseEntity<ResponseDto<AccountResponseDto>> me() {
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

    return ResponseDto.success(this.accountConverter.toAccountResponseDto(accountEntity));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<UserResponseDto>> userMe() {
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
    String email = userData.get("email");

    UserEntity userEntity = this.userRepository.findByEmail(email).orElse(null);
    if (userEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    return ResponseDto.success(this.userConverter.toUserResponseDto(userEntity));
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

  private String generateSlug(String fullName) {
    if (fullName == null) {
      return "";
    }
    String temp = fullName.toLowerCase().trim()
        .replaceAll("[^a-z0-9\\s-]", "")
        .replaceAll("[\\s-]+", "-");
    if (temp.startsWith("-")) {
      temp = temp.substring(1);
    }
    if (temp.endsWith("-")) {
      temp = temp.substring(0, temp.length() - 1);
    }
    return temp;
  }

  private String generateUniqueSlug(String fullName) {
    String baseSlug = generateSlug(fullName);
    String slug = baseSlug;
    int counter = 1;
    while (this.userRepository.findBySlug(slug).isPresent()) {
      slug = baseSlug + "-" + counter;
      counter++;
    }
    return slug;
  }
}
