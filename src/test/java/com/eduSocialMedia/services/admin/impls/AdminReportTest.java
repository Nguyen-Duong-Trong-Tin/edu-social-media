package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.reports.ReportCreateDto;
import com.eduSocialMedia.dtos.reports.ReportDetailDto;
import com.eduSocialMedia.dtos.reports.ReportHandleDto;
import com.eduSocialMedia.dtos.reports.ReportItemDto;
import com.eduSocialMedia.dtos.reports.ReportQueueItemDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.ReportActionEnum;
import com.eduSocialMedia.enums.ReportReasonEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;
import com.eduSocialMedia.enums.UserArticleStatusEnum;
import com.eduSocialMedia.exceptions.ForbiddenException;
import com.eduSocialMedia.repositories.AbuseReportRepository;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.entities.AbuseReportEntity;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminReportService;
import com.eduSocialMedia.services.admin.AdminUserService;
import com.eduSocialMedia.services.client.ClientReportService;

class AdminReportTest extends AdminTestBase {
  private static final String[] CODES = { PermissionCode.VIEW_ABUSE_REPORTS, PermissionCode.HANDLE_ABUSE_REPORTS,
      PermissionCode.LOCK_USERS, PermissionCode.EDIT_POST, PermissionCode.DELETE_POST, PermissionCode.EDIT_GROUPS,
      PermissionCode.DELETE_GROUPS };

  @Autowired
  private AbuseReportRepository reportRepository;
  @Autowired
  private UserArticleRepository userArticleRepository;
  @Autowired
  private GroupArticleRepository groupArticleRepository;
  @Autowired
  private GroupMemberRepository groupMemberRepository;
  @Autowired
  private ClientReportService clientReportService;
  @Autowired
  private AdminReportService reportService;
  @Autowired
  private AdminUserService userService;

  private AccountEntity admin;
  private UserEntity an;
  private UserEntity binh;
  private UserEntity chi;
  private UserEntity dung;
  private UserArticleEntity article;

  @BeforeEach
  void setUp() {
    admin = loginAsAdmin(CODES);
    an = createUser("An");
    binh = createUser("Bình");
    chi = createUser("Chi");
    dung = createUser("Dũng");
    article = createArticle(an, UserArticleStatusEnum.PUBLIC);
  }

  @Test
  void threeReportsAboutOneArticleAreOneItemHandledAtOnce() {
    long before = data(reportService.countOpen()).getCount();
    created(report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM));
    created(report(chi, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.VIOLENCE));
    created(report(dung, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.VIOLENCE));

    assertThat(data(reportService.countOpen()).getCount()).isEqualTo(before + 1);
    ReportQueueItemDto item = queueItem(ReportStatusEnum.OPEN, ReportTargetEnum.USER_ARTICLE, article.getId());
    assertThat(item.getReportCount()).isEqualTo(3);
    assertThat(item.getTopReason()).isEqualTo(ReportReasonEnum.VIOLENCE);
    assertThat(item.getTargetLabel()).isEqualTo("Bài viết");
    assertThat(item.getOwner().getId()).isEqualTo(an.getId());
    assertThat(item.isTargetExists()).isTrue();
    assertThat(item.getFirstReportedAt()).isBeforeOrEqualTo(item.getLastReportedAt());
    assertThat(data(userService.findSummary(an.getId())).getOpenReportCount()).isEqualTo(3);

    data(handle(ReportTargetEnum.USER_ARTICLE, article.getId(), ReportActionEnum.HIDE_CONTENT));

    assertThat(reportsAbout(article.getId())).hasSize(3).allSatisfy(report -> {
      assertThat(report.getStatus()).isEqualTo(ReportStatusEnum.RESOLVED);
      assertThat(report.getResolution()).isEqualTo(ReportActionEnum.HIDE_CONTENT);
      assertThat(report.getHandledByAccountId()).isEqualTo(admin.getId());
      assertThat(report.getHandledAt()).isNotNull();
    });
    assertThat(article.getIsActive()).isFalse();
    assertThat(data(reportService.countOpen()).getCount()).isEqualTo(before);
    assertThat(logsOf(admin)).extracting(AdminAuditLogEntity::getAction)
        .containsExactlyInAnyOrder(AuditActionEnum.HIDE, AuditActionEnum.HANDLE_REPORT);
    assertError(handle(ReportTargetEnum.USER_ARTICLE, article.getId(), ReportActionEnum.DISMISS), 409,
        "REPORT_ALREADY_HANDLED");
  }

  @Test
  void theMostReportedComesFirstThenTheOldest() {
    UserArticleEntity second = createArticle(an, UserArticleStatusEnum.PUBLIC);
    UserArticleEntity third = createArticle(an, UserArticleStatusEnum.PUBLIC);
    report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM);
    report(binh, ReportTargetEnum.USER_ARTICLE, second.getId(), ReportReasonEnum.SPAM);
    report(binh, ReportTargetEnum.USER_ARTICLE, third.getId(), ReportReasonEnum.SPAM);
    report(chi, ReportTargetEnum.USER_ARTICLE, third.getId(), ReportReasonEnum.SPAM);

    List<Long> mine = List.of(article.getId(), second.getId(), third.getId());
    assertThat(queue(ReportStatusEnum.OPEN, ReportTargetEnum.USER_ARTICLE).stream()
        .map(ReportQueueItemDto::getTargetId).filter(mine::contains))
        .containsExactly(third.getId(), article.getId(), second.getId());
  }

  @Test
  void theQueueOfOneUserHasTheUserAndAllOfTheirArticles() {
    GroupEntity group = createGroup("Nhóm " + UUID.randomUUID());
    join(group, an, GroupMemberRoleEnum.MEMBER);
    join(group, binh, GroupMemberRoleEnum.MEMBER);
    GroupArticleEntity groupArticle = createGroupArticle(group, an);
    created(report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.SPAM));
    created(report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM));
    created(report(binh, ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportReasonEnum.SPAM));
    created(report(binh, ReportTargetEnum.USER, chi.getId(), ReportReasonEnum.SPAM));

    ResponseSpecification<ReportQueueItemDto> queue = data(
        reportService.findQueue(ReportStatusEnum.OPEN, null, an.getId(), PageRequest.of(0, 2)));

    assertThat(queue.getItems()).extracting(ReportQueueItemDto::getTargetType)
        .containsExactly(ReportTargetEnum.USER, ReportTargetEnum.USER_ARTICLE);
    assertThat(queue.getTotalItems()).isEqualTo(3);
    assertThat(data(userService.findSummary(an.getId())).getOpenReportCount()).isEqualTo(3);
  }

  @Test
  void withoutThePermissionOfTheActionNothingChanges() {
    report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.FAKE_ACCOUNT);
    report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM);
    AccountEntity limited = loginAsAdmin(PermissionCode.VIEW_ABUSE_REPORTS, PermissionCode.HANDLE_ABUSE_REPORTS);

    assertThatThrownBy(() -> handle(ReportTargetEnum.USER, an.getId(), ReportActionEnum.LOCK_USER))
        .isInstanceOf(ForbiddenException.class);
    for (ReportActionEnum action : List.of(ReportActionEnum.LOCK_USER, ReportActionEnum.HIDE_CONTENT,
        ReportActionEnum.DELETE_CONTENT)) {
      assertThatThrownBy(() -> handle(ReportTargetEnum.USER_ARTICLE, article.getId(), action))
          .isInstanceOf(ForbiddenException.class);
    }

    assertThat(an.getIsActive()).isTrue();
    assertThat(article.getIsActive()).isTrue();
    assertThat(reportsAbout(an.getId())).extracting(AbuseReportEntity::getStatus)
        .containsExactly(ReportStatusEnum.OPEN);
    assertThat(logsOf(limited)).isEmpty();
    data(handle(ReportTargetEnum.USER, an.getId(), ReportActionEnum.DISMISS));
    assertThat(reportsAbout(an.getId())).extracting(AbuseReportEntity::getStatus)
        .containsExactly(ReportStatusEnum.DISMISSED);
  }

  @Test
  void lockingGoesForTheAuthorAndNeverMentionsReports() {
    report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM);

    ReportHandleDto lock = ReportHandleDto.builder().action(ReportActionEnum.LOCK_USER).lockDays(5).build();
    assertError(reportService.handle(ReportTargetEnum.USER_ARTICLE, article.getId(), lock), 400,
        "Days must be 1, 7 or 30");
    lock.setLockDays(7);
    data(reportService.handle(ReportTargetEnum.USER_ARTICLE, article.getId(), lock));

    assertThat(an.getIsActive()).isFalse();
    assertThat(an.getLockedUntil()).isEqualTo(an.getLockedAt().plusDays(7));
    assertThat(an.getLockedReason()).isEqualTo("Vi phạm quy định của cộng đồng");
    assertThat(article.getIsActive()).isTrue();

    // Already locked: the report stays open, for another action
    report(binh, ReportTargetEnum.USER_ARTICLE, createArticle(an, UserArticleStatusEnum.PUBLIC).getId(),
        ReportReasonEnum.SPAM);
    Long other = reportRepository.findAll().getLast().getTargetId();
    assertError(reportService.handle(ReportTargetEnum.USER_ARTICLE, other, lock), 409, "ALREADY_LOCKED");
    assertThat(reportsAbout(other)).extracting(AbuseReportEntity::getStatus).containsExactly(ReportStatusEnum.OPEN);
  }

  @Test
  void deletedContentGoesToTheTrashAndCanOnlyBeDismissed() {
    GroupEntity group = createGroup("Nhóm " + UUID.randomUUID());
    join(group, an, GroupMemberRoleEnum.OWNER);
    created(report(binh, ReportTargetEnum.GROUP, group.getId(), ReportReasonEnum.OTHER));
    assertThat(queueItem(ReportStatusEnum.OPEN, ReportTargetEnum.GROUP, group.getId()).getOwner().getId())
        .isEqualTo(an.getId());

    data(handle(ReportTargetEnum.GROUP, group.getId(), ReportActionEnum.DELETE_CONTENT));
    assertThat(group.getIsDeleted()).isTrue();
    assertThat(group.getDeletedByAccountId()).isEqualTo(admin.getId());
    assertThat(queueItem(ReportStatusEnum.RESOLVED, ReportTargetEnum.GROUP, group.getId()).isTargetExists())
        .isFalse();

    // Deleted by its author while the report was waiting
    created(report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM));
    article.setIsDeleted(true);
    userArticleRepository.saveAndFlush(article);
    ReportQueueItemDto item = queueItem(ReportStatusEnum.OPEN, ReportTargetEnum.USER_ARTICLE, article.getId());
    assertThat(item.isTargetExists()).isFalse();
    assertThat(item.getTargetLabel()).isEqualTo("Bài viết");
    assertThat(handle(ReportTargetEnum.USER_ARTICLE, article.getId(), ReportActionEnum.HIDE_CONTENT)
        .getStatusCode().value()).isEqualTo(404);
    data(handle(ReportTargetEnum.USER_ARTICLE, article.getId(), ReportActionEnum.DISMISS));
  }

  @Test
  void someActionsMakeNoSenseForSomeTargets() {
    report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.OTHER);
    GroupEntity group = createGroup("Nhóm " + UUID.randomUUID());
    GroupArticleEntity groupArticle = createGroupArticle(group, an);
    report(binh, ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportReasonEnum.OTHER);
    report(binh, ReportTargetEnum.GROUP, group.getId(), ReportReasonEnum.OTHER);

    assertNotAllowed(ReportTargetEnum.USER, an.getId(), ReportActionEnum.HIDE_CONTENT);
    assertNotAllowed(ReportTargetEnum.USER, an.getId(), ReportActionEnum.DELETE_CONTENT);
    assertNotAllowed(ReportTargetEnum.GROUP, group.getId(), ReportActionEnum.LOCK_USER);
    assertNotAllowed(ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportActionEnum.LOCK_USER);

    data(handle(ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportActionEnum.DELETE_CONTENT));
    assertThat(groupArticle.getIsDeleted()).isTrue();
    data(handle(ReportTargetEnum.GROUP, group.getId(), ReportActionEnum.HIDE_CONTENT));
    assertThat(group.getIsActive()).isFalse();
  }

  @Test
  void theDetailShowsTheContentAndEveryReport() {
    GroupEntity group = createGroup("Nhóm " + UUID.randomUUID());
    GroupArticleEntity groupArticle = createGroupArticle(group, an);
    assertNotFound(reportService.findDetail(ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId()),
        "Report not found");

    clientReportService.create(ReportCreateDto.builder().targetType(ReportTargetEnum.GROUP_ARTICLE)
        .targetId(groupArticle.getId()).reason(ReportReasonEnum.OTHER).note("  sai sự thật ").build(), binh);
    data(handle(ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportActionEnum.DISMISS));
    created(report(binh, ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportReasonEnum.SPAM));
    created(report(chi, ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportReasonEnum.SPAM));

    ReportDetailDto detail = data(reportService.findDetail(ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId()));
    assertThat(detail.getContent()).isEqualTo("Mô tả");
    assertThat(detail.getGroupName()).isEqualTo(group.getName());
    assertThat(detail.getOwner().getFullName()).isEqualTo("An");
    assertThat(detail.getIsOwnerActive()).isTrue();
    assertThat(detail.getOpenCount()).isEqualTo(2);
    assertThat(detail.getOwnerOtherReportCount()).isZero();
    created(report(chi, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM));
    created(report(chi, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.SPAM));
    assertThat(data(reportService.findDetail(ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId()))
        .getOwnerOtherReportCount()).isEqualTo(2);
    assertThat(data(reportService.findDetail(ReportTargetEnum.USER, an.getId())).getOwnerOtherReportCount())
        .isEqualTo(4);
    assertThat(detail.getReports()).extracting(item -> item.getReporter().getFullName())
        .containsExactly("Chi", "Bình", "Bình");
    ReportItemDto handled = detail.getReports().getLast();
    assertThat(handled.getNote()).isEqualTo("sai sự thật");
    assertThat(handled.getHandledByName()).isEqualTo(admin.getFullName());
    assertThat(handled.getStatus()).isEqualTo(ReportStatusEnum.DISMISSED);
  }

  @Test
  void onlyWhatTheUserCanSeeCanBeReported() {
    UserArticleEntity friendsOnly = createArticle(an, UserArticleStatusEnum.FRIENDS);
    UserArticleEntity hidden = createArticle(an, UserArticleStatusEnum.PUBLIC);
    hidden.setIsActive(false);
    userArticleRepository.saveAndFlush(hidden);
    GroupEntity hiddenGroup = createGroup("Nhóm " + UUID.randomUUID());
    GroupArticleEntity inHiddenGroup = createGroupArticle(hiddenGroup, an);
    hiddenGroup.setIsActive(false);
    groupRepository.saveAndFlush(hiddenGroup);

    assertInvisible(binh, ReportTargetEnum.USER_ARTICLE, friendsOnly.getId());
    assertInvisible(binh, ReportTargetEnum.USER_ARTICLE, hidden.getId());
    assertInvisible(binh, ReportTargetEnum.GROUP, hiddenGroup.getId());
    assertInvisible(binh, ReportTargetEnum.GROUP_ARTICLE, inHiddenGroup.getId());
    assertInvisible(binh, ReportTargetEnum.USER, -1L);

    befriend(an, binh);
    created(report(binh, ReportTargetEnum.USER_ARTICLE, friendsOnly.getId(), ReportReasonEnum.SPAM));
    block(an, chi);
    assertInvisible(chi, ReportTargetEnum.USER, an.getId());
    assertInvisible(chi, ReportTargetEnum.USER_ARTICLE, article.getId());
    // Whoever I blocked is still shown to me
    block(dung, an);
    created(report(dung, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.HARASSMENT));
  }

  @Test
  void nobodyReportsThemselvesOrTwice() {
    GroupEntity group = createGroup("Nhóm " + UUID.randomUUID());
    join(group, an, GroupMemberRoleEnum.OWNER);
    GroupArticleEntity groupArticle = createGroupArticle(group, an);
    for (ResponseEntity<ResponseDto<Object>> response : List.of(
        report(an, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.SPAM),
        report(an, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM),
        report(an, ReportTargetEnum.GROUP, group.getId(), ReportReasonEnum.SPAM),
        report(an, ReportTargetEnum.GROUP_ARTICLE, groupArticle.getId(), ReportReasonEnum.SPAM))) {
      assertError(response, 403, "CANNOT_TARGET_SELF");
    }

    created(report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.SPAM));
    assertError(report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.OTHER), 409, "ALREADY_REPORTED");
    data(handle(ReportTargetEnum.USER, an.getId(), ReportActionEnum.DISMISS));
    created(report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.OTHER));
  }

  @Test
  void atMostTwentyReportsAnHour() {
    for (int i = 0; i < 20; i++) {
      created(report(binh, ReportTargetEnum.USER_ARTICLE, createArticle(an, UserArticleStatusEnum.PUBLIC).getId(),
          ReportReasonEnum.SPAM));
    }
    assertError(report(binh, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM), 429,
        "TOO_MANY_REQUESTS");
    created(report(chi, ReportTargetEnum.USER_ARTICLE, article.getId(), ReportReasonEnum.SPAM));
  }

  // Users can send reports, and nothing else: there is no way to ask who reported what
  @Test
  void usersCannotReadReports() {
    assertThat(ClientReportService.class.getDeclaredMethods()).extracting(Method::getName).containsExactly("create");
    assertThat(report(binh, ReportTargetEnum.USER, an.getId(), ReportReasonEnum.SPAM).getBody().getData()).isNull();
  }

  private ResponseEntity<ResponseDto<Object>> report(UserEntity reporter, ReportTargetEnum type, Long id,
      ReportReasonEnum reason) {
    return clientReportService.create(
        ReportCreateDto.builder().targetType(type).targetId(id).reason(reason).build(), reporter);
  }

  private ResponseEntity<ResponseDto<Object>> handle(ReportTargetEnum type, Long id, ReportActionEnum action) {
    return reportService.handle(type, id, ReportHandleDto.builder().action(action).build());
  }

  private void assertNotAllowed(ReportTargetEnum type, Long id, ReportActionEnum action) {
    assertError(handle(type, id, action), 409, "ACTION_NOT_ALLOWED_FOR_TARGET");
  }

  private void assertInvisible(UserEntity reporter, ReportTargetEnum type, Long id) {
    assertNotFound(report(reporter, type, id, ReportReasonEnum.SPAM), "Report target not found");
  }

  private static void created(ResponseEntity<ResponseDto<Object>> response) {
    assertThat(response.getStatusCode().value()).isEqualTo(201);
  }

  private List<ReportQueueItemDto> queue(ReportStatusEnum status, ReportTargetEnum type) {
    return data(reportService.findQueue(status, type, null, PageRequest.of(0, 50))).getItems();
  }

  private ReportQueueItemDto queueItem(ReportStatusEnum status, ReportTargetEnum type, Long id) {
    List<ReportQueueItemDto> items = queue(status, type).stream().filter(item -> id.equals(item.getTargetId()))
        .toList();
    assertThat(items).hasSize(1);
    return items.getFirst();
  }

  private List<AbuseReportEntity> reportsAbout(Long targetId) {
    return reportRepository.findAll().stream().filter(report -> targetId.equals(report.getTargetId())).toList();
  }

  private UserArticleEntity createArticle(UserEntity author, UserArticleStatusEnum status) {
    return userArticleRepository
        .saveAndFlush(UserArticleEntity.builder().content("Bài viết").status(status).user(author).build());
  }

  private GroupArticleEntity createGroupArticle(GroupEntity group, UserEntity author) {
    return groupArticleRepository.saveAndFlush(GroupArticleEntity.builder().name("Bài trong nhóm")
        .slug(UUID.randomUUID().toString()).description("Mô tả").group(group).author(author).build());
  }

  private void join(GroupEntity group, UserEntity user, GroupMemberRoleEnum role) {
    groupMemberRepository.saveAndFlush(GroupMemberEntity.builder().group(group).user(user).role(role).build());
  }
}
