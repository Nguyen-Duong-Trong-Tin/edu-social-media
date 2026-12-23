package com.eduSocialMedia.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.PublicApi;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.enums.AuthTypeEnum;

/**
 * Fails when a new meeting or friend endpoint is public by mistake, or open to the wrong kind of account.
 */
class EndpointSecurityTest {
  @Test
  void onlyTheWebhookAndTheGuestEndpointsArePublic() throws ClassNotFoundException {
    List<String> open = new ArrayList<>();
    int checked = 0;
    for (Method endpoint : endpoints("Meeting", "LiveKit")) {
      checked++;
      String name = endpoint.getDeclaringClass().getSimpleName() + "." + endpoint.getName();
      Auth auth = endpoint.getAnnotation(Auth.class);
      if (endpoint.isAnnotationPresent(PublicApi.class)) {
        open.add(name);
        assertThat(auth).as(name).isNull();
        continue;
      }
      assertThat(auth).as(name).isNotNull();
      boolean isAdmin = endpoint.getDeclaringClass().getPackageName().endsWith(".admin");
      assertThat(auth.value()).as(name).containsExactly(isAdmin ? AuthTypeEnum.ACCOUNT : AuthTypeEnum.USER);
    }

    assertThat(checked).isGreaterThan(70);
    assertThat(open).containsExactlyInAnyOrder("LiveKitWebhookController.receive",
        "ClientMeetingGuestController.findPublicInfo", "ClientMeetingGuestController.create",
        "ClientMeetingGuestController.findMine", "ClientMeetingGuestController.cancelMine");
  }

  @Test
  void friendAndBlockEndpointsAreForUsers() throws ClassNotFoundException {
    List<Method> endpoints = endpoints("ClientFriend", "ClientUserBlock");
    assertThat(endpoints).hasSizeGreaterThanOrEqualTo(17);
    for (Method endpoint : endpoints) {
      Auth auth = endpoint.getAnnotation(Auth.class);
      assertThat(auth).as(endpoint.getName()).isNotNull();
      assertThat(auth.value()).as(endpoint.getName()).containsExactly(AuthTypeEnum.USER);
    }
  }

  @Test
  void adminFriendshipEndpointsNeedTheUsersPermission() throws ClassNotFoundException {
    List<Method> endpoints = endpoints("AdminFriendship");
    assertThat(endpoints).hasSize(3);
    for (Method endpoint : endpoints) {
      Auth auth = endpoint.getAnnotation(Auth.class);
      assertThat(auth).as(endpoint.getName()).isNotNull();
      assertThat(auth.value()).as(endpoint.getName()).containsExactly(AuthTypeEnum.ACCOUNT);
      assertThat(auth.permissions()).as(endpoint.getName()).containsExactly(PermissionCode.VIEW_USERS);
    }
  }

  // Nobody writes in the name of somebody else, and permission codes only exist in the code
  @Test
  void adminsCannotMakeMessagesSubmissionsOrPermissions() throws ClassNotFoundException {
    assertThat(endpoints("AdminChatMessage", "ClientChatMessage")).extracting(Method::getName)
        .containsOnly("find", "findById", "delete");
    assertThat(endpoints("AdminPermission")).extracting(Method::getName).containsOnly("find", "findById");
    assertThat(endpoints("AdminGroupTaskSubmission")).extracting(Method::getName).doesNotContain("create");
  }

  @Test
  void announcementsAreManagedByAccountsAndReadByUsers() throws ClassNotFoundException {
    assertThat(endpoints("ClientAnnouncement")).singleElement().satisfies(endpoint -> assertThat(
        endpoint.getAnnotation(Auth.class).value()).containsExactly(AuthTypeEnum.USER));
    assertThat(endpoints("AdminAnnouncement")).hasSize(5).allSatisfy(endpoint -> {
      assertThat(endpoint.getAnnotation(Auth.class).value()).containsExactly(AuthTypeEnum.ACCOUNT);
      assertThat(endpoint.getAnnotation(Auth.class).permissions())
          .containsExactly(PermissionCode.MANAGE_ANNOUNCEMENTS);
    });
  }

  @Test
  void reportsAreSentByUsersAndReadByAccounts() throws ClassNotFoundException {
    assertThat(endpoints("ClientReport")).singleElement().satisfies(endpoint -> assertThat(
        endpoint.getAnnotation(Auth.class).value()).containsExactly(AuthTypeEnum.USER));
    assertThat(endpoints("AdminReport")).hasSize(4).allSatisfy(endpoint -> assertThat(
        endpoint.getAnnotation(Auth.class).permissions()).containsExactly(endpoint.getName().equals("handle")
            ? PermissionCode.HANDLE_ABUSE_REPORTS : PermissionCode.VIEW_ABUSE_REPORTS));
  }

  @Test
  void theTrashNeedsItsOwnPermission() throws ClassNotFoundException {
    assertThat(endpoints("AdminTrash")).hasSize(2).allSatisfy(endpoint -> assertThat(
        endpoint.getAnnotation(Auth.class).permissions()).containsExactly(PermissionCode.RESTORE_DATA));
  }

  @Test
  void theAuditLogNeedsItsOwnPermission() throws ClassNotFoundException {
    assertThat(endpoints("AdminAuditLog")).singleElement().satisfies(endpoint -> {
      Auth auth = endpoint.getAnnotation(Auth.class);
      assertThat(auth.value()).containsExactly(AuthTypeEnum.ACCOUNT);
      assertThat(auth.permissions()).containsExactly(PermissionCode.VIEW_AUDIT_LOGS);
    });
  }

  // Those that need no more than a login check the rest themselves, or only touch the caller's own account
  @Test
  void everyAdminEndpointIsForAccountsWithAPermission() throws ClassNotFoundException {
    List<String> withoutPermission = new ArrayList<>();
    for (Method endpoint : endpoints("Admin")) {
      String name = endpoint.getDeclaringClass().getSimpleName() + "." + endpoint.getName();
      Auth auth = endpoint.getAnnotation(Auth.class);
      if (auth != null) {
        assertThat(auth.value()).as(name).containsExactly(AuthTypeEnum.ACCOUNT);
      }
      if (auth == null || auth.permissions().length == 0) {
        withoutPermission.add(name);
      }
    }
    assertThat(withoutPermission).containsExactlyInAnyOrder("AdminAuthController.login",
        "AdminAuthController.refreshToken", "AdminAuthController.me", "AdminAuthController.verifyToken",
        "AdminAuthController.logout", "AdminAuthController.updateProfile", "AdminAuthController.changePassword",
        "AdminOverviewController.find", "AdminSearchController.search",
        "AdminUserController.bulk", "AdminUserArticleController.bulk", "AdminGroupArticleController.bulk",
        // The menu of the admin app, and an unfinished endpoint that AuthInterceptor refuses
        "AdminSettingSidebarLinkController.find", "AdminSettingSidebarLinkController.findById",
        "AdminUserArticleFileController.create");
  }

  @Test
  void moderatingUsersNeedsTheRightPermission() throws ClassNotFoundException {
    for (Method endpoint : endpoints("AdminUserController")) {
      String[] permissions = endpoint.getAnnotation(Auth.class).permissions();
      switch (endpoint.getName()) {
        case "lock", "unlock", "forceLogout" -> assertThat(permissions).containsExactly(PermissionCode.LOCK_USERS);
        case "resetPassword" -> assertThat(permissions).containsExactly(PermissionCode.EDIT_USERS);
        case "export" ->
          assertThat(permissions).containsExactlyInAnyOrder(PermissionCode.EXPORT_DATA, PermissionCode.VIEW_USERS);
        default -> {
        }
      }
    }
  }

  private static List<Method> endpoints(String... controllerNames) throws ClassNotFoundException {
    ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
    List<Method> endpoints = new ArrayList<>();
    for (BeanDefinition definition : scanner.findCandidateComponents("com.eduSocialMedia.controllers")) {
      Class<?> controller = Class.forName(definition.getBeanClassName());
      String name = controller.getSimpleName();
      if (Arrays.stream(controllerNames).anyMatch(name::contains)) {
        Arrays.stream(controller.getDeclaredMethods())
            .filter(method -> AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class))
            .forEach(endpoints::add);
      }
    }
    return endpoints;
  }
}
