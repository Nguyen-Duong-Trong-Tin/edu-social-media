package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.accounts.AccountCreateDto;
import com.eduSocialMedia.dtos.auditLogs.AuditLogFindDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.dtos.roles.RoleReplacePermissionsDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.RoleEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminAccountService;
import com.eduSocialMedia.services.admin.AdminAuditLogService;
import com.eduSocialMedia.services.admin.AdminGroupService;
import com.eduSocialMedia.services.admin.AdminRoleService;
import com.eduSocialMedia.services.admin.AdminUserService;

class AdminAuditTest extends AdminTestBase {
  private static final String SECRET = "S3cret-never-logged";

  @Autowired
  private AuditLogService auditLogService;
  @Autowired
  private AdminAuditLogService adminAuditLogService;
  @Autowired
  private AdminGroupService groupService;
  @Autowired
  private AdminUserService userService;
  @Autowired
  private AdminAccountService accountService;
  @Autowired
  private AdminRoleService roleService;
  @Autowired
  private PlatformTransactionManager transactionManager;

  @Test
  void updatingAGroupLeavesOneRowWithTheAccountAndTheIp() {
    AccountEntity admin = loginAsAdmin();
    GroupEntity group = createGroup("Toán 12");

    data(groupService.update(group.getId(), GroupUpdateDto.builder().name("Toán 12A").description("Mới").build()));

    List<AdminAuditLogEntity> logs = logsOf(admin);
    assertThat(logs).hasSize(1);
    AdminAuditLogEntity log = logs.get(0);
    assertThat(log.getAccountName()).isEqualTo("Quản trị viên");
    assertThat(log.getIp()).isEqualTo(IP);
    assertThat(log.getAction()).isEqualTo(AuditActionEnum.UPDATE);
    assertThat(log.getTargetType()).isEqualTo(AuditTargetEnum.GROUP);
    assertThat(log.getTargetId()).isEqualTo(group.getId());
    assertThat(log.getTargetLabel()).isEqualTo("Toán 12A");
    assertThat(log.getDetail().split(", ")).containsExactlyInAnyOrder("name", "description");
    assertThat(log.getCreatedAt()).isNotNull();
  }

  @Test
  void hidingAndShowingHaveTheirOwnActions() {
    AccountEntity admin = loginAsAdmin();
    GroupEntity group = createGroup("Lý");

    data(groupService.update(group.getId(), GroupUpdateDto.builder().isActive(false).build()));
    data(groupService.update(group.getId(), GroupUpdateDto.builder().isActive(true).build()));
    data(groupService.update(group.getId(), GroupUpdateDto.builder().isActive(true).build()));

    assertThat(logsOf(admin)).extracting(AdminAuditLogEntity::getAction)
        .containsExactlyInAnyOrder(AuditActionEnum.HIDE, AuditActionEnum.SHOW);
  }

  @Test
  void deletingMarksWhoDidItAndWhen() {
    AccountEntity admin = loginAsAdmin();
    GroupEntity group = createGroup("Hoá");

    data(groupService.delete(group.getId()));

    assertThat(group.getIsDeleted()).isTrue();
    assertThat(group.getDeletedByAccountId()).isEqualTo(admin.getId());
    assertThat(group.getDeletedAt()).isNotNull();
    assertThat(logsOf(admin)).singleElement().extracting(AdminAuditLogEntity::getAction)
        .isEqualTo(AuditActionEnum.DELETE);
  }

  @Test
  void passwordsNeverReachTheLog() {
    RoleEntity role = createRole(PermissionCode.VIEW_USERS);
    AccountEntity admin = loginAsAdmin();

    data(userService.create(UserCreateDto.builder().fullName("An").email("an-audit@example.com").password(SECRET)
        .build()));
    data(accountService.create(AccountCreateDto.builder().fullName("Bình").userName("binh-audit").password(SECRET)
        .roleId(role.getId()).build()));

    List<AdminAuditLogEntity> logs = logsOf(admin);
    assertThat(logs).hasSize(2);
    List<String> hashes = List.of(userRepository.findByEmail("an-audit@example.com").orElseThrow().getPassword(),
        accountRepository.findByUserName("binh-audit").orElseThrow().getPassword());
    for (AdminAuditLogEntity log : logs) {
      String text = log.getTargetLabel() + " " + log.getDetail();
      assertThat(text).doesNotContain(SECRET).doesNotContain(hashes);
    }
  }

  @Test
  void changingPermissionsListsWhatWasAddedAndRemoved() {
    RoleEntity role = createRole(PermissionCode.VIEW_USERS);
    Long viewGroups = permission(PermissionCode.VIEW_GROUPS).getId();
    AccountEntity admin = loginAsAdmin();

    data(roleService.replacePermissions(role.getId(),
        RoleReplacePermissionsDto.builder().permissionIds(Set.of(viewGroups)).build()));

    assertThat(logsOf(admin)).singleElement().satisfies(log -> {
      assertThat(log.getAction()).isEqualTo(AuditActionEnum.CHANGE_PERMISSIONS);
      assertThat(log.getDetail()).isEqualTo("+PERM_VIEW_GROUPS, -PERM_VIEW_USERS");
    });
  }

  @Test
  void theSystemHasNoAccountAndLongLabelsAreCut() {
    auditLogService.recordSystem(AuditActionEnum.UNLOCK, AuditTargetEnum.USER, -5L, "a ".repeat(400), null);

    AdminAuditLogEntity log = auditLogRepository.findAll().stream().filter(item -> Long.valueOf(-5).equals(item.getTargetId()))
        .findFirst().orElseThrow();
    assertThat(log.getAccountId()).isNull();
    assertThat(log.getAccountName()).isEqualTo("Hệ thống");
    assertThat(log.getTargetLabel()).hasSizeLessThanOrEqualTo(255).endsWith("…");
  }

  @Test
  void findsByFiltersNewestFirst() {
    AccountEntity admin = loginAsAdmin();
    GroupEntity first = createGroup("Sinh");
    GroupEntity second = createGroup("Sử");
    data(groupService.update(first.getId(), GroupUpdateDto.builder().name("Sinh học").build()));
    data(groupService.update(second.getId(), GroupUpdateDto.builder().name("Lịch sử").build()));
    data(groupService.delete(second.getId()));

    var all = data(adminAuditLogService.find(AuditLogFindDto.builder().accountId(admin.getId()).build(),
        PageRequest.of(0, 2)));
    assertThat(all.getTotalItems()).isEqualTo(3);
    assertThat(all.getTotalPages()).isEqualTo(2);
    assertThat(all.getItems().get(0).getAction()).isEqualTo(AuditActionEnum.DELETE);

    LocalDate today = LocalDate.now();
    var updates = AuditLogFindDto.builder().accountId(admin.getId()).action(AuditActionEnum.UPDATE)
        .targetType(AuditTargetEnum.GROUP).targetId(second.getId()).from(today.minusDays(1)).to(today.plusDays(1));
    assertThat(data(adminAuditLogService.find(updates.build(), PageRequest.of(0, 10))).getItems()).hasSize(1);
    assertThat(data(adminAuditLogService.find(updates.from(today.minusDays(9)).to(today.minusDays(5)).build(),
        PageRequest.of(0, 10))).getItems()).isEmpty();
  }

  // Outside the test's own transaction, to see a real rollback
  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void aRolledBackActionLeavesNoRow() {
    long targetId = -System.nanoTime();
    TransactionTemplate transaction = new TransactionTemplate(transactionManager);

    transaction.executeWithoutResult(status -> {
      auditLogService.recordSystem(AuditActionEnum.DELETE, AuditTargetEnum.GROUP, targetId, "x", null);
      auditLogRepository.flush();
      status.setRollbackOnly();
    });

    assertThat(auditLogRepository.findAll()).noneMatch(log -> Long.valueOf(targetId).equals(log.getTargetId()));
    assertThatThrownBy(() -> auditLogService.recordSystem(AuditActionEnum.DELETE, AuditTargetEnum.GROUP, targetId,
        "x", null)).isInstanceOf(IllegalTransactionStateException.class);
  }
}
