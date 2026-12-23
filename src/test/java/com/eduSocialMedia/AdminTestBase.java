package com.eduSocialMedia;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.eduSocialMedia.dtos.auth.AuthPrincipal;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.AdminAuditLogRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.GroupTopicRepository;
import com.eduSocialMedia.repositories.PermissionRepository;
import com.eduSocialMedia.repositories.RoleRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupTopicEntity;
import com.eduSocialMedia.repositories.entities.PermissionEntity;
import com.eduSocialMedia.repositories.entities.RoleEntity;

/**
 * For tests of the admin services: they read the account and the IP from the request.
 */
public abstract class AdminTestBase extends SocialTestBase {
  protected static final String IP = "203.0.113.7";

  @Autowired
  protected AccountRepository accountRepository;
  @Autowired
  protected RoleRepository roleRepository;
  @Autowired
  protected PermissionRepository permissionRepository;
  @Autowired
  protected AdminAuditLogRepository auditLogRepository;
  @Autowired
  protected GroupRepository groupRepository;
  @Autowired
  protected GroupTopicRepository groupTopicRepository;

  /** Without codes, the role gets every permission. */
  protected RoleEntity createRole(String... codes) {
    Set<PermissionEntity> permissions = codes.length == 0 ? new HashSet<>(permissionRepository.findAll())
        : Arrays.stream(codes).map(this::permission).collect(Collectors.toSet());
    return roleRepository.saveAndFlush(
        RoleEntity.builder().name("Role " + UUID.randomUUID()).permissions(permissions).build());
  }

  // The older permissions come from the sample data, which a test database may lack
  protected PermissionEntity permission(String code) {
    return permissionRepository.findAll().stream().filter(item -> code.equals(item.getCode())).findFirst()
        .orElseGet(() -> permissionRepository
            .saveAndFlush(PermissionEntity.builder().name(code).code(code).category("test").build()));
  }

  protected AccountEntity createAccount(RoleEntity role) {
    return accountRepository.saveAndFlush(AccountEntity.builder().fullName("Quản trị viên")
        .userName(UUID.randomUUID().toString()).password("x").role(role).build());
  }

  protected AccountEntity loginAsAdmin(String... codes) {
    AccountEntity account = createAccount(createRole(codes));
    loginAs(account.getUserName(), AuthTypeEnum.ACCOUNT);
    return account;
  }

  protected void loginAs(String subject, AuthTypeEnum type) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(IP);
    request.setAttribute(AuthPrincipal.ATTRIBUTE, new AuthPrincipal(subject, type));
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
  }

  protected GroupEntity createGroup(String name) {
    String unique = UUID.randomUUID().toString();
    GroupTopicEntity topic = groupTopicRepository
        .saveAndFlush(GroupTopicEntity.builder().name(unique).slug(unique).build());
    return groupRepository.saveAndFlush(GroupEntity.builder().name(name).slug(unique).groupTopic(topic).build());
  }

  protected List<AdminAuditLogEntity> logsOf(AccountEntity account) {
    return auditLogRepository.findAll().stream().filter(log -> account.getId().equals(log.getAccountId())).toList();
  }
}
