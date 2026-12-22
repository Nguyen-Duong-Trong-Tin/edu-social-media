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
import com.eduSocialMedia.enums.AuthTypeEnum;

/**
 * Fails when a new meeting endpoint is public by mistake, or open to the wrong kind of account.
 */
class MeetingEndpointSecurityTest {
  @Test
  void onlyTheWebhookAndTheGuestEndpointsArePublic() throws ClassNotFoundException {
    List<String> open = new ArrayList<>();
    int checked = 0;
    for (Method endpoint : meetingEndpoints()) {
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

  private static List<Method> meetingEndpoints() throws ClassNotFoundException {
    ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
    List<Method> endpoints = new ArrayList<>();
    for (BeanDefinition definition : scanner.findCandidateComponents("com.eduSocialMedia.controllers")) {
      Class<?> controller = Class.forName(definition.getBeanClassName());
      String name = controller.getSimpleName();
      if (name.contains("Meeting") || name.contains("LiveKit")) {
        Arrays.stream(controller.getDeclaredMethods())
            .filter(method -> AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class))
            .forEach(endpoints::add);
      }
    }
    return endpoints;
  }
}
