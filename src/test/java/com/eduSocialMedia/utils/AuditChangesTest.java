package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.PropertyAccessorFactory;

import com.eduSocialMedia.dtos.accounts.AccountUpdateDto;
import com.eduSocialMedia.dtos.chatRooms.ChatRoomUpdateDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleUpdateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionUpdateDto;
import com.eduSocialMedia.dtos.groupTasks.GroupTaskUpdateDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicUpdateDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.dtos.roles.RoleUpdateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleUpdateDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.ChatRoomEntity;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskSubmissionEntity;
import com.eduSocialMedia.repositories.entities.GroupTopicEntity;
import com.eduSocialMedia.repositories.entities.RoleEntity;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

class AuditChangesTest {
  static Stream<Arguments> updates() {
    return Stream.of(Arguments.of(AccountUpdateDto.class, AccountEntity.class),
        Arguments.of(ChatRoomUpdateDto.class, ChatRoomEntity.class),
        Arguments.of(GroupArticleUpdateDto.class, GroupArticleEntity.class),
        Arguments.of(GroupTaskSubmissionUpdateDto.class, GroupTaskSubmissionEntity.class),
        Arguments.of(GroupTaskUpdateDto.class, GroupTaskEntity.class),
        Arguments.of(GroupTopicUpdateDto.class, GroupTopicEntity.class),
        Arguments.of(GroupUpdateDto.class, GroupEntity.class), Arguments.of(RoleUpdateDto.class, RoleEntity.class),
        Arguments.of(UserArticleUpdateDto.class, UserArticleEntity.class),
        Arguments.of(UserUpdateDto.class, UserEntity.class));
  }

  // A DTO field that the entity lacks would make the update fail
  @ParameterizedTest
  @MethodSource("updates")
  void everyFieldOfTheUpdateExistsOnTheEntity(Class<?> dto, Class<?> entity) {
    var target = PropertyAccessorFactory.forBeanPropertyAccess(BeanUtils.instantiateClass(entity));
    for (var property : BeanUtils.getPropertyDescriptors(dto)) {
      String name = property.getName();
      if (!name.equals("class")) {
        assertThat(target.isReadableProperty(name)
            || name.endsWith("Id") && target.isReadableProperty(name.substring(0, name.length() - 2)))
            .as("%s.%s", entity.getSimpleName(), name).isTrue();
      }
    }
  }

  @Test
  void listsOnlyWhatChanges() {
    GroupTopicEntity topic = GroupTopicEntity.builder().id(3L).build();
    GroupEntity group = GroupEntity.builder().name("Toán").description("cũ").groupTopic(topic).build();

    AuditChanges changes = AuditChanges.between(
        GroupUpdateDto.builder().name("Toán").description("mới").groupTopicId(4L).build(), group);

    assertThat(changes.fields()).containsExactlyInAnyOrder("description", "groupTopicId");
    assertThat(AuditChanges.between(GroupUpdateDto.builder().groupTopicId(3L).build(), group).isEmpty()).isTrue();
  }
}
