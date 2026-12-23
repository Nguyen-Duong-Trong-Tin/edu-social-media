package com.eduSocialMedia.services.client.impls;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ContentBulkDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleFindDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.ClientGroupTaskSubmissionCreateDto;
import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionFindDto;
import com.eduSocialMedia.dtos.groupTasks.GroupTaskFindDto;
import com.eduSocialMedia.dtos.groups.GroupFindDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleFindDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleResponseDto;
import com.eduSocialMedia.enums.ContentBulkActionEnum;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.UserArticleStatusEnum;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.GroupTaskRepository;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminGroupService;
import com.eduSocialMedia.services.admin.AdminUserArticleService;
import com.eduSocialMedia.services.client.ClientGroupArticleService;
import com.eduSocialMedia.services.client.ClientGroupMemberService;
import com.eduSocialMedia.services.client.ClientGroupService;
import com.eduSocialMedia.services.client.ClientGroupTaskService;
import com.eduSocialMedia.services.client.ClientGroupTaskSubmissionService;
import com.eduSocialMedia.services.client.ClientUserArticleService;
import com.eduSocialMedia.utils.MeetingAccessUtil;

/**
 * What an admin hides must be gone for users, however they ask for it.
 */
class HiddenContentTest extends AdminTestBase {
  private static final PageRequest PAGE = PageRequest.of(0, 20);

  @Autowired
  private UserArticleRepository userArticleRepository;
  @Autowired
  private GroupArticleRepository groupArticleRepository;
  @Autowired
  private GroupTaskRepository groupTaskRepository;
  @Autowired
  private GroupMemberRepository groupMemberRepository;
  @Autowired
  private AdminUserArticleService adminArticleService;
  @Autowired
  private AdminGroupService adminGroupService;
  @Autowired
  private ClientUserArticleService articleService;
  @Autowired
  private ClientGroupService groupService;
  @Autowired
  private ClientGroupArticleService groupArticleService;
  @Autowired
  private ClientGroupTaskService groupTaskService;
  @Autowired
  private ClientGroupTaskSubmissionService submissionService;
  @Autowired
  private ClientGroupMemberService memberService;
  @Autowired
  private MeetingAccessUtil meetingAccessUtil;

  private UserEntity owner;
  private UserEntity member;
  private GroupEntity group;
  private GroupArticleEntity groupArticle;
  private GroupTaskEntity task;

  @BeforeEach
  void setUp() {
    permission(PermissionCode.EDIT_POST);
    loginAsAdmin();
    owner = createUser("Chủ");
    member = createUser("Thành viên");
    group = createGroup("Nhóm " + UUID.randomUUID());
    join(owner, GroupMemberRoleEnum.OWNER);
    join(member, GroupMemberRoleEnum.MEMBER);
    groupArticle = groupArticleRepository.saveAndFlush(GroupArticleEntity.builder().name("Bài").slug(unique())
        .group(group).author(owner).build());
    task = groupTaskRepository.saveAndFlush(GroupTaskEntity.builder().name("Bài tập").slug(unique()).group(group)
        .createdBy(owner).build());
  }

  @Test
  void onlyTheOwnerSeesAHiddenArticle() {
    UserArticleEntity article = userArticleRepository.saveAndFlush(UserArticleEntity.builder().content("Xin chào")
        .status(UserArticleStatusEnum.PUBLIC).user(owner).build());
    assertThat(articles(member, null)).hasSize(1);

    data(adminArticleService.bulk(new ContentBulkDto(List.of(article.getId()), ContentBulkActionEnum.HIDE)));

    assertThat(articles(member, null)).isEmpty();
    assertThat(articles(member, false)).isEmpty();
    assertNotFound(articleService.findById(article.getId(), member), "User article not found");
    assertThat(articles(owner, null)).singleElement().extracting(UserArticleResponseDto::getIsActive)
        .isEqualTo(false);
    assertThat(data(articleService.findById(article.getId(), owner)).getUserFullName()).isEqualTo("Chủ");
    assertThat(data(adminArticleService.find(UserArticleFindDto.builder().userId(owner.getId()).build(), PAGE))
        .getItems()).hasSize(1);
  }

  @Test
  void hiddenArticlesAndTasksOfAGroupAreMissing() {
    groupArticle.setIsActive(false);
    groupArticleRepository.saveAndFlush(groupArticle);
    task.setIsActive(false);
    groupTaskRepository.saveAndFlush(task);

    assertGroupContentIsMissing();
    assertThat(data(groupService.findById(group.getId())).getName()).isEqualTo(group.getName());
  }

  @Test
  void aHiddenGroupTakesEverythingAlong() {
    var submission = data(submissionService.create(submission(), member));
    assertThat(data(groupArticleService.findById(groupArticle.getId())).getAuthorFullName()).isEqualTo("Chủ");

    data(adminGroupService.update(group.getId(), GroupUpdateDto.builder().isActive(false).build()));

    assertNotFound(groupService.findById(group.getId()), "Group not found");
    assertNotFound(groupService.findBySlug(group.getSlug(), owner), "Group not found");
    assertThat(data(groupService.findMine(owner))).isEmpty();
    assertThat(data(groupService.find(GroupFindDto.builder().name(group.getName()).isActive(false).build(), PAGE))
        .getItems()).isEmpty();
    assertGroupContentIsMissing();
    assertNotFound(submissionService.findById(submission.getId(), member), "Group task submission not found");
    assertThat(data(submissionService.find(new GroupTaskSubmissionFindDto(), PAGE, member)).getItems()).isEmpty();
    assertNotFound(memberService.find(group.getId(), owner), "Group not found");
    assertNotFound(memberService.update(group.getId(), member.getId(),
        new GroupMemberUpdateDto(GroupMemberRoleEnum.TEACHER), owner), "Group not found");
    assertNotFound(memberService.delete(group.getId(), member.getId(), member), "Group not found");
  }

  @Test
  void noNewSessionStartsInAHiddenGroupButARunningOneGoesOn() {
    MeetingEntity meeting = MeetingEntity.builder().id(-1L).host(owner).group(group).build();
    assertThat(meetingAccessUtil.resolveJoinMode(meeting, owner.getId(), null))
        .isEqualTo(MeetingJoinModeEnum.DIRECT);

    group.setIsActive(false);

    assertThat(meetingAccessUtil.resolveJoinMode(meeting, owner.getId(), null))
        .isEqualTo(MeetingJoinModeEnum.DENIED);
    assertThat(meetingAccessUtil.resolveJoinMode(meeting, owner.getId(),
        MeetingSessionEntity.builder().id(-1L).build())).isEqualTo(MeetingJoinModeEnum.DIRECT);
  }

  private void assertGroupContentIsMissing() {
    for (Boolean filter : new Boolean[] { null, true, false }) {
      assertThat(data(groupArticleService.find(GroupArticleFindDto.builder().groupId(group.getId()).isActive(filter)
          .build(), PAGE)).getItems()).isEmpty();
      assertThat(data(groupTaskService.find(GroupTaskFindDto.builder().groupId(group.getId()).isActive(filter)
          .build(), PAGE)).getItems()).isEmpty();
    }
    assertNotFound(groupArticleService.findById(groupArticle.getId()), "Group article not found");
    assertNotFound(groupTaskService.findById(task.getId()), "Group task not found");
    assertNotFound(submissionService.create(submission(), member), "Group task not found");
  }

  private ClientGroupTaskSubmissionCreateDto submission() {
    return ClientGroupTaskSubmissionCreateDto.builder().name("Bài nộp").groupTaskId(task.getId()).build();
  }

  private List<UserArticleResponseDto> articles(UserEntity viewer, Boolean isActive) {
    return data(articleService.find(UserArticleFindDto.builder().userId(owner.getId()).isActive(isActive).build(),
        PAGE, viewer)).getItems();
  }

  private void join(UserEntity user, GroupMemberRoleEnum role) {
    groupMemberRepository.saveAndFlush(GroupMemberEntity.builder().group(group).user(user).role(role).build());
  }

  private static String unique() {
    return UUID.randomUUID().toString();
  }
}
