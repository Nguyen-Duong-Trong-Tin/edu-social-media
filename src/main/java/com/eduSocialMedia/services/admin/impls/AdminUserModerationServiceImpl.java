package com.eduSocialMedia.services.admin.impls;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.BulkResultDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.auth.TemporaryPasswordResponseDto;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserBulkDto;
import com.eduSocialMedia.dtos.users.UserLockDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.UserBulkActionEnum;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminUserModerationService;
import com.eduSocialMedia.services.admin.AdminUserService;
import com.eduSocialMedia.utils.BulkUtil;
import com.eduSocialMedia.utils.CurrentAccountUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.PasswordUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;
import com.eduSocialMedia.utils.ValidationUtil;

@Service
public class AdminUserModerationServiceImpl implements AdminUserModerationService {
  private static final Set<Integer> LOCK_DAYS = Set.of(1, 7, 30);

  private final UserRepository userRepository;
  private final AdminUserService adminUserService;
  private final AuditLogService auditLogService;
  private final TokenVersionUtil tokenVersionUtil;
  private final PasswordUtil passwordUtil;
  private final BulkUtil bulkUtil;
  private final CurrentAccountUtil currentAccountUtil;
  private final MeetingTimeUtil meetingTimeUtil;

  AdminUserModerationServiceImpl(UserRepository userRepository, AdminUserService adminUserService,
      AuditLogService auditLogService, TokenVersionUtil tokenVersionUtil, PasswordUtil passwordUtil, BulkUtil bulkUtil,
      CurrentAccountUtil currentAccountUtil, MeetingTimeUtil meetingTimeUtil) {
    this.userRepository = userRepository;
    this.adminUserService = adminUserService;
    this.auditLogService = auditLogService;
    this.tokenVersionUtil = tokenVersionUtil;
    this.passwordUtil = passwordUtil;
    this.bulkUtil = bulkUtil;
    this.currentAccountUtil = currentAccountUtil;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AdminUserResponseDto>> lock(Long id, UserLockDto dto) {
    if (!isValidDays(dto.getDays())) {
      return ResponseDto.badRequest(List.of("Days must be 1, 7 or 30"));
    }
    UserEntity user = findAndLockRow(id);
    if (user == null) {
      return ResponseDto.notFound("User not found");
    }
    if (!Boolean.TRUE.equals(user.getIsActive())) {
      return ResponseDto.conflict(List.of("ALREADY_LOCKED"));
    }

    String reason = dto.getReason().trim();
    LocalDateTime now = this.meetingTimeUtil.now().truncatedTo(ChronoUnit.SECONDS);
    user.lock(reason, now, dto.getDays() == null ? null : now.plusDays(dto.getDays()),
        this.currentAccountUtil.get().getId());
    this.tokenVersionUtil.revokeTokens(user);
    this.auditLogService.record(AuditActionEnum.LOCK, AuditTargetEnum.USER, id, user.getFullName(),
        reason + (dto.getDays() == null ? "" : " (" + dto.getDays() + " ngày)"));
    return this.adminUserService.findById(id);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AdminUserResponseDto>> unlock(Long id) {
    UserEntity user = findAndLockRow(id);
    if (user == null) {
      return ResponseDto.notFound("User not found");
    }
    if (Boolean.TRUE.equals(user.getIsActive())) {
      return ResponseDto.conflict(List.of("NOT_LOCKED"));
    }

    user.unlock();
    this.userRepository.save(user);
    this.tokenVersionUtil.evict(user);
    this.auditLogService.record(AuditActionEnum.UNLOCK, AuditTargetEnum.USER, id, user.getFullName(), null);
    return this.adminUserService.findById(id);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> forceLogout(Long id) {
    UserEntity user = findAndLockRow(id);
    if (user == null) {
      return ResponseDto.notFound("User not found");
    }

    this.tokenVersionUtil.revokeTokens(user);
    this.auditLogService.record(AuditActionEnum.FORCE_LOGOUT, AuditTargetEnum.USER, id, user.getFullName(), null);
    return ResponseDto.success(null);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<TemporaryPasswordResponseDto>> resetPassword(Long id) {
    UserEntity user = findAndLockRow(id);
    if (user == null) {
      return ResponseDto.notFound("User not found");
    }

    String temporaryPassword = this.passwordUtil.newTemporaryPassword();
    user.setPassword(this.passwordUtil.encode(temporaryPassword));
    this.tokenVersionUtil.revokeTokens(user);
    this.auditLogService.record(AuditActionEnum.RESET_PASSWORD, AuditTargetEnum.USER, id, user.getFullName(), null);
    return PasswordUtil.toResponse(temporaryPassword);
  }

  // Not @Transactional: every user has a transaction of their own
  @Override
  public ResponseEntity<ResponseDto<BulkResultDto>> bulk(UserBulkDto dto) {
    this.currentAccountUtil.require(
        dto.getAction() == UserBulkActionEnum.DELETE ? PermissionCode.DELETE_USERS : PermissionCode.LOCK_USERS);
    return switch (dto.getAction()) {
      case LOCK -> {
        if (ValidationUtil.isNullOrEmpty(dto.getReason())) {
          yield ResponseDto.badRequest(List.of("Reason is not blank"));
        }
        if (!isValidDays(dto.getDays())) {
          yield ResponseDto.badRequest(List.of("Days must be 1, 7 or 30"));
        }
        UserLockDto lock = new UserLockDto(dto.getReason(), dto.getDays());
        yield this.bulkUtil.run(dto.getIds(), id -> lock(id, lock));
      }
      case UNLOCK -> this.bulkUtil.run(dto.getIds(), this::unlock);
      case DELETE -> this.bulkUtil.run(dto.getIds(), this.adminUserService::delete);
    };
  }

  private static boolean isValidDays(Integer days) {
    return days == null || LOCK_DAYS.contains(days);
  }

  // Until the transaction ends, so that two admins cannot both lock the user
  private UserEntity findAndLockRow(Long id) {
    return this.userRepository.lockAllByIds(List.of(id)).stream()
        .filter(user -> !Boolean.TRUE.equals(user.getIsDeleted())).findFirst().orElse(null);
  }
}
