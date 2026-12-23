package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.BulkFailureDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.auth.AuthUserLoginDto;
import com.eduSocialMedia.dtos.auth.AuthUserLoginResponseDto;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.dtos.users.AdminUserResponseDto;
import com.eduSocialMedia.dtos.users.UserBulkDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.dtos.users.UserLockDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.enums.UserBulkActionEnum;
import com.eduSocialMedia.exceptions.ForbiddenException;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.UserLockService;
import com.eduSocialMedia.services.admin.AdminUserModerationService;
import com.eduSocialMedia.services.admin.AdminUserService;
import com.eduSocialMedia.services.client.ClientAuthService;
import com.eduSocialMedia.services.client.ClientUserService;

class AdminUserModerationTest extends AdminTestBase {
  private static final String PASSWORD = "Mat-khau-1";

  @Autowired
  private AdminUserModerationService moderationService;
  @Autowired
  private AdminUserService userService;
  @Autowired
  private ClientAuthService authService;
  @Autowired
  private ClientUserService clientUserService;
  @Autowired
  private UserLockService userLockService;
  @Autowired
  private GroupMemberRepository groupMemberRepository;
  @Autowired
  private PasswordEncoder passwordEncoder;

  private AccountEntity admin;
  private UserEntity an;

  @BeforeEach
  void setUp() {
    permission(PermissionCode.LOCK_USERS);
    admin = loginAsAdmin();
    an = createUser("Nguyễn An");
    an.setPassword(passwordEncoder.encode(PASSWORD));
    userRepository.saveAndFlush(an);
  }

  @Test
  void aLockedUserIsLoggedOutAndToldWhyOnlyWithTheRightPassword() {
    AdminUserResponseDto locked = data(moderationService.lock(an.getId(), new UserLockDto("  Spam ", 7)));

    assertThat(locked.getIsActive()).isFalse();
    assertThat(locked.getLockedReason()).isEqualTo("Spam");
    assertThat(locked.getLockedUntil()).isEqualTo(locked.getLockedAt().plusDays(7));
    assertThat(locked.getLockedByName()).isEqualTo(admin.getFullName());
    assertThat(an.getTokenVersion()).isEqualTo(1);
    assertThat(logsOf(admin)).singleElement().satisfies(log -> {
      assertThat(log.getAction()).isEqualTo(AuditActionEnum.LOCK);
      assertThat(log.getDetail()).isEqualTo("Spam (7 ngày)");
    });

    ResponseEntity<ResponseDto<AuthUserLoginResponseDto>> right = login(PASSWORD);
    assertThat(right.getStatusCode().value()).isEqualTo(403);
    assertThat(right.getBody().getErrors()).containsExactly("USER_LOCKED", "Spam", locked.getLockedUntil().toString());
    assertError(login("sai"), 400, "Email or password is incorrect");
  }

  @Test
  void lockingAndUnlockingTwiceAreConflicts() {
    data(moderationService.lock(an.getId(), new UserLockDto("Spam", null)));
    assertError(moderationService.lock(an.getId(), new UserLockDto("Spam", 1)), 409, "ALREADY_LOCKED");

    AdminUserResponseDto unlocked = data(moderationService.unlock(an.getId()));
    assertThat(unlocked.getIsActive()).isTrue();
    assertThat(unlocked.getLockedReason()).isNull();
    assertThat(unlocked.getLockedAt()).isNull();
    assertError(moderationService.unlock(an.getId()), 409, "NOT_LOCKED");
    assertThat(login(PASSWORD).getStatusCode().value()).isEqualTo(200);
    assertThat(logsOf(admin)).hasSize(2);
  }

  @Test
  void onlySomeDurationsAndExistingUsers() {
    assertError(moderationService.lock(an.getId(), new UserLockDto("Spam", 2)), 400, "Days must be 1, 7 or 30");
    assertNotFound(moderationService.lock(-1L, new UserLockDto("Spam", 1)), "User not found");
    assertNotFound(moderationService.unlock(-1L), "User not found");
    assertNotFound(moderationService.forceLogout(-1L), "User not found");
    assertNotFound(moderationService.resetPassword(-1L), "User not found");
    assertThat(logsOf(admin)).isEmpty();
  }

  @Test
  void anExpiredLockEndsAtTheNextLogin() {
    data(moderationService.lock(an.getId(), new UserLockDto("Spam", 1)));
    expireLock();

    assertThat(data(login(PASSWORD)).getUser().getIsActive()).isTrue();

    assertSystemUnlocked();
  }

  @Test
  void theJobUnlocksOnlyExpiredLocks() {
    UserEntity binh = createUser("Bình");
    data(moderationService.lock(an.getId(), new UserLockDto("Spam", 1)));
    data(moderationService.lock(binh.getId(), new UserLockDto("Spam", null)));
    expireLock();

    userLockService.unlockAllExpired();
    userLockService.unlockAllExpired();

    assertThat(userRepository.findById(an.getId()).orElseThrow().getIsActive()).isTrue();
    assertThat(userRepository.findById(binh.getId()).orElseThrow().getIsActive()).isFalse();
    assertSystemUnlocked();
  }

  @Test
  void aTemporaryPasswordWorksAndIsNotStoredAnywhere() {
    var response = moderationService.resetPassword(an.getId());
    String temporary = data(response).getTemporaryPassword();

    assertThat(temporary).hasSize(12);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    assertThat(login(PASSWORD).getStatusCode().value()).isEqualTo(400);
    assertThat(login(temporary).getStatusCode().value()).isEqualTo(200);
    assertThat(an.getTokenVersion()).isEqualTo(1);
    assertThat(logsOf(admin)).singleElement().satisfies(log -> {
      assertThat(log.getAction()).isEqualTo(AuditActionEnum.RESET_PASSWORD);
      assertThat(log.getDetail()).isNull();
    });
  }

  @Test
  void oneBadRowDoesNotStopTheOthers() {
    UserEntity binh = createUser("Bình");
    data(moderationService.lock(binh.getId(), new UserLockDto("Trước đó", null)));

    var result = data(moderationService.bulk(UserBulkDto.builder().ids(List.of(an.getId(), -1L, binh.getId(), -1L))
        .action(UserBulkActionEnum.LOCK).reason("Spam").build()));

    assertThat(result.getSucceeded()).isEqualTo(1);
    assertThat(result.getFailed()).containsExactly(new BulkFailureDto(-1L, "NOT_FOUND"),
        new BulkFailureDto(binh.getId(), "ALREADY_LOCKED"));
    assertThat(an.getIsActive()).isFalse();
    assertError(moderationService.bulk(UserBulkDto.builder().ids(List.of(an.getId()))
        .action(UserBulkActionEnum.LOCK).build()), 400, "Reason is not blank");
  }

  @Test
  void everyBulkActionNeedsItsOwnPermission() {
    loginAsAdmin(PermissionCode.LOCK_USERS);
    UserBulkDto delete = UserBulkDto.builder().ids(List.of(an.getId())).action(UserBulkActionEnum.DELETE).build();
    assertThatThrownBy(() -> moderationService.bulk(delete)).isInstanceOf(ForbiddenException.class);

    loginAsAdmin(PermissionCode.DELETE_USERS);
    UserBulkDto lock = UserBulkDto.builder().ids(List.of(an.getId())).action(UserBulkActionEnum.LOCK).reason("x")
        .build();
    assertThatThrownBy(() -> moderationService.bulk(lock)).isInstanceOf(ForbiddenException.class);
    assertThat(data(moderationService.bulk(delete)).getSucceeded()).isEqualTo(1);
    assertThat(an.getIsDeleted()).isTrue();
  }

  @Test
  void findsByKeywordAndDaysAndSortsByAllowedColumnsOnly() {
    UserEntity percent = createUser("100% An toàn");
    var page = PageRequest.of(0, 50, Sort.by("password"));

    assertThat(ids(UserFindDto.builder().keyword("0% an").build(), page)).containsExactly(percent.getId());
    assertThat(ids(UserFindDto.builder().keyword(an.getEmail().toUpperCase()).build(), page))
        .containsExactly(an.getId());
    LocalDate tomorrow = LocalDate.now().plusDays(1);
    assertThat(ids(UserFindDto.builder().keyword(an.getEmail()).createdFrom(tomorrow).build(), page)).isEmpty();
    assertThat(ids(UserFindDto.builder().keyword("example.com").build(), page)).startsWith(percent.getId(), an.getId());
    assertThat(ids(UserFindDto.builder().keyword("example.com").build(), PageRequest.of(0, 50, Sort.by("fullName"))))
        .contains(percent.getId(), an.getId());
  }

  @Test
  void summaryAndGroupsComeFromCounts() {
    befriend(an, createUser("Bình"), createUser("Chi"));
    groupMemberRepository.saveAndFlush(GroupMemberEntity.builder().group(createGroup("Toán")).user(an).build());
    groupMemberRepository.saveAndFlush(GroupMemberEntity.builder().group(createGroup("Lý")).user(an)
        .status(GroupMemberStatusEnum.PENDING).build());

    var summary = data(userService.findSummary(an.getId()));
    assertThat(summary.getFriendCount()).isEqualTo(2);
    assertThat(summary.getGroupCount()).isEqualTo(1);
    assertThat(summary.getArticleCount()).isZero();
    var groups = data(userService.findGroups(an.getId(), PageRequest.of(0, 1)));
    assertThat(groups.getTotalItems()).isEqualTo(2);
    assertThat(groups.getItems()).singleElement().satisfies(group -> {
      assertThat(group.getName()).isEqualTo("Lý");
      assertThat(group.getStatus()).isEqualTo(GroupMemberStatusEnum.PENDING);
    });
    assertNotFound(userService.findSummary(-1L), "User not found");
  }

  @Test
  void theExportFollowsTheFiltersAndIsLogged() {
    UserEntity formula = createUser("=1+1");

    ResponseEntity<byte[]> response = userService.export(UserFindDto.builder().keyword(formula.getEmail()).build(),
        PageRequest.of(0, 1));

    String csv = new String(response.getBody(), StandardCharsets.UTF_8);
    assertThat(csv.lines()).hasSize(2);
    assertThat(csv).contains("\"'=1+1\"").contains(formula.getEmail());
    assertThat(response.getHeaders().getFirst("X-Truncated")).isEqualTo("false");
    assertThat(logsOf(admin)).singleElement().satisfies(log -> {
      assertThat(log.getAction()).isEqualTo(AuditActionEnum.EXPORT);
      assertThat(log.getDetail()).isEqualTo("keyword=" + formula.getEmail());
    });
  }

  @Test
  void usersChangeTheirOwnPassword() {
    assertError(change("sai", "Mat-khau-moi"), 400, "WRONG_CURRENT_PASSWORD");
    assertError(change(PASSWORD, "ngan"), 400, "WEAK_PASSWORD");
    assertError(change(PASSWORD, "ă".repeat(40)), 400, "New password is too long");
    data(change(PASSWORD, "Mat-khau-moi"));

    assertThat(an.getTokenVersion()).isEqualTo(1);
    assertThat(login("Mat-khau-moi").getStatusCode().value()).isEqualTo(200);
    for (int i = 0; i < 5; i++) {
      assertError(change("sai", "Mat-khau-moi"), 400, "WRONG_CURRENT_PASSWORD");
    }
    assertError(change("Mat-khau-moi", "Mat-khau-khac"), 429, "TOO_MANY_REQUESTS");
  }

  private ResponseEntity<ResponseDto<Object>> change(String current, String next) {
    return clientUserService.changePassword(new ChangePasswordDto(current, next), an);
  }

  private ResponseEntity<ResponseDto<AuthUserLoginResponseDto>> login(String password) {
    return authService.loginUser(AuthUserLoginDto.builder().email(an.getEmail()).password(password).build());
  }

  private List<Long> ids(UserFindDto query, PageRequest page) {
    return data(userService.find(query, page)).getItems().stream().map(AdminUserResponseDto::getId).toList();
  }

  private void expireLock() {
    an.setLockedUntil(LocalDateTime.now().minusMinutes(1));
    userRepository.saveAndFlush(an);
  }

  private void assertSystemUnlocked() {
    assertThat(auditLogRepository.findAll().stream().filter(log -> an.getId().equals(log.getTargetId())
        && log.getAccountId() == null)).singleElement().extracting(AdminAuditLogEntity::getAction)
        .isEqualTo(AuditActionEnum.UNLOCK);
  }
}
