package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.overview.OverviewDto;
import com.eduSocialMedia.dtos.search.SearchResultDto;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.enums.OverviewPartEnum;
import com.eduSocialMedia.enums.SearchTypeEnum;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.OverviewRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminOverviewService;
import com.eduSocialMedia.services.admin.AdminSearchService;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.OverviewStatsUtil;

class AdminOverviewTest extends AdminTestBase {
  @Autowired
  private AdminOverviewService overviewService;
  @Autowired
  private AdminSearchService searchService;
  @Autowired
  private OverviewStatsUtil overviewStatsUtil;
  @Autowired
  private MeetingTimeUtil meetingTimeUtil;
  @Autowired
  private MeetingRepository meetingRepository;
  @Autowired
  private GroupMemberRepository groupMemberRepository;
  @Autowired
  private JdbcTemplate jdbcTemplate;
  @MockitoSpyBean
  private OverviewRepository overviewRepository;

  private LocalDate today;

  @BeforeEach
  void setUp() {
    clearCache();
    today = meetingTimeUtil.now().toLocalDate();
  }

  @Test
  void usersAreCountedByTheirDayInVietnam() {
    loginAsAdmin(PermissionCode.VIEW_USERS);
    OverviewDto before = data(overviewService.find(7));
    clearCache();

    createdAt(createUser("Đầu ngày"), today.atStartOfDay());
    createdAt(createUser("Cuối hôm qua"), today.atStartOfDay().minusSeconds(1));
    createdAt(createUser("Ngày đầu kỳ"), today.minusDays(6).atStartOfDay());
    createdAt(createUser("Kỳ trước"), today.minusDays(6).atStartOfDay().minusSeconds(1));
    createdAt(createUser("Trước nữa"), today.minusDays(13).atStartOfDay().minusSeconds(1));
    UserEntity deleted = createUser("Đã xoá");
    deleted.setIsDeleted(true);
    userRepository.saveAndFlush(deleted);

    OverviewDto after = data(overviewService.find(7));
    assertThat(after.getTotals().getUsers().getTotal() - before.getTotals().getUsers().getTotal()).isEqualTo(5);
    assertThat(after.getTotals().getUsers().getNewCount() - before.getTotals().getUsers().getNewCount())
        .isEqualTo(3);
    assertThat(after.getDaily()).hasSize(7);
    assertThat(after.getDaily().getFirst().getDate()).isEqualTo(today.minusDays(6));
    assertThat(after.getDaily().getLast().getDate()).isEqualTo(today);
    assertThat(added(before, after, 6)).isEqualTo(1);
    assertThat(added(before, after, 5)).isEqualTo(1);
    assertThat(added(before, after, 0)).isEqualTo(1);
    assertThat(after.getDaily().stream().mapToLong(OverviewDto.Day::getUsers).sum())
        .isEqualTo(after.getTotals().getUsers().getNewCount());
  }

  @Test
  void theChangeComparesWithAsManyDaysBefore() {
    // Numbers of their own, whatever the database holds
    doReturn(100L).when(overviewRepository).count(OverviewPartEnum.MEETINGS);
    doReturn(Map.of(today, 6L, today.minusDays(6), 3L, today.minusDays(7), 8L))
        .when(overviewRepository).countByDay(eq(OverviewPartEnum.MEETINGS), any(), any());
    loginAsAdmin(PermissionCode.VIEW_MEETINGS);

    OverviewDto.Total week = data(overviewService.find(7)).getTotals().getMeetings();
    assertThat(week.getTotal()).isEqualTo(100);
    assertThat(week.getNewCount()).isEqualTo(9);
    assertThat(week.getChange()).isEqualTo(12.5);
    assertThat(data(overviewService.find(30)).getTotals().getMeetings().getChange()).isNull();
  }

  @Test
  void whatTheAccountMayNotSeeIsNotEvenQueried() {
    loginAsAdmin(PermissionCode.VIEW_GROUPS);

    OverviewDto overview = data(overviewService.find(30));

    assertThat(overview.getTotals().getUsers()).isNull();
    assertThat(overview.getTotals().getMeetings()).isNull();
    assertThat(overview.getTotals().getGroups()).isNotNull();
    // Only those in groups
    assertThat(overview.getTotals().getArticles()).isNotNull();
    assertThat(overview.getTodo().getOpenReports()).isNull();
    assertThat(overview.getTodo().getExpiringLocks()).isNull();
    assertThat(overview.getTodo().getPendingMembers()).isNotNull();
    assertThat(overview.getDaily()).hasSize(30)
        .allSatisfy(day -> assertThat(day.getUsers()).isNull())
        .allSatisfy(day -> assertThat(day.getArticles()).isNotNull());
    for (OverviewPartEnum part : List.of(OverviewPartEnum.USERS, OverviewPartEnum.USER_ARTICLES,
        OverviewPartEnum.MEETINGS)) {
      verify(overviewRepository, never()).count(part);
      verify(overviewRepository, never()).countByDay(eq(part), any(), any());
    }

    // The cache holds what others may see, and does not give it away
    loginAsAdmin(PermissionCode.VIEW_AUDIT_LOGS);
    OverviewDto nothing = data(overviewService.find(30));
    assertThat(nothing.getDaily()).isNull();
    assertThat(nothing.getTotals().getGroups()).isNull();
    assertThat(nothing.getTotals().getArticles()).isNull();
  }

  @Test
  void theNumbersAreKeptForEveryAccount() {
    loginAsAdmin(PermissionCode.VIEW_USERS);
    data(overviewService.find(90));
    loginAsAdmin(PermissionCode.VIEW_USERS);
    data(overviewService.find(90));
    verify(overviewRepository).count(OverviewPartEnum.USERS);

    for (int days : new int[] { 0, 8, -7, 365 }) {
      assertError(overviewService.find(days), 400, "Days must be 7, 30 or 90");
    }
  }

  @Test
  void whatWaitsForAnAdminIsAlwaysUpToDate() {
    loginAsAdmin(PermissionCode.VIEW_USERS, PermissionCode.VIEW_GROUPS, PermissionCode.VIEW_ABUSE_REPORTS);
    OverviewDto.Todo before = data(overviewService.find(7)).getTodo();

    LocalDateTime now = meetingTimeUtil.now();
    lock(createUser("Sắp mở"), now.plusHours(23));
    lock(createUser("Còn lâu"), now.plusHours(25));
    lock(createUser("Không thời hạn"), null);
    GroupEntity group = createGroup("Nhóm " + UUID.randomUUID());
    join(group, createUser("Chờ"), GroupMemberStatusEnum.PENDING);
    join(group, createUser("Đã vào"), GroupMemberStatusEnum.APPROVED);
    GroupEntity deletedGroup = createGroup("Nhóm " + UUID.randomUUID());
    join(deletedGroup, createUser("Chờ mãi"), GroupMemberStatusEnum.PENDING);
    deletedGroup.setIsDeleted(true);
    groupRepository.saveAndFlush(deletedGroup);

    OverviewDto.Todo after = data(overviewService.find(7)).getTodo();
    assertThat(after.getExpiringLocks()).isEqualTo(before.getExpiringLocks() + 1);
    assertThat(after.getPendingMembers()).isEqualTo(before.getPendingMembers() + 1);
    assertThat(after.getOpenReports()).isEqualTo(before.getOpenReports());
  }

  @Test
  void searchFindsOnlyWhatTheAccountMaySee() {
    String word = "tìm" + UUID.randomUUID().toString().substring(0, 8);
    UserEntity user = createUser("Người " + word);
    for (int i = 0; i < 6; i++) {
      createGroup("Nhóm " + word.toUpperCase() + i);
    }
    MeetingEntity meeting = meetingRepository.saveAndFlush(MeetingEntity.builder().title("Họp " + word)
        .code(UUID.randomUUID().toString().substring(0, 12)).host(user).build());

    loginAsAdmin(PermissionCode.VIEW_USERS, PermissionCode.VIEW_GROUPS, PermissionCode.VIEW_MEETINGS);
    assertThat(search(word)).extracting(SearchResultDto::getType).containsExactly(SearchTypeEnum.USER,
        SearchTypeEnum.GROUP, SearchTypeEnum.GROUP, SearchTypeEnum.GROUP, SearchTypeEnum.GROUP, SearchTypeEnum.GROUP,
        SearchTypeEnum.MEETING);
    assertThat(search(user.getEmail())).singleElement().satisfies(result -> {
      assertThat(result.getTitle()).isEqualTo(user.getFullName());
      assertThat(result.getSubtitle()).isEqualTo(user.getEmail());
    });
    assertThat(search(" " + meeting.getCode() + " ")).singleElement()
        .satisfies(result -> assertThat(result.getId()).isEqualTo(meeting.getId()));

    loginAsAdmin(PermissionCode.VIEW_GROUPS);
    assertThat(search(word)).hasSize(5).allSatisfy(result -> assertThat(result.getType())
        .isEqualTo(SearchTypeEnum.GROUP));
  }

  @Test
  void wildcardsAndShortWordsFindNothing() {
    createUser("Nguyễn Văn An");
    loginAsAdmin(PermissionCode.VIEW_USERS);

    for (String q : new String[] { null, "", "  ", "a", " a ", "%", "%%", "__", "%_", "!!" }) {
      assertThat(search(q)).as("%s", q).isEmpty();
    }
    createUser("Giảm 100%% nhé");
    assertThat(search("%%")).hasSize(1);
  }

  private List<SearchResultDto> search(String q) {
    return data(searchService.search(q));
  }

  private void clearCache() {
    ((Map<?, ?>) ReflectionTestUtils.getField(overviewStatsUtil, "cache")).clear();
  }

  private static long added(OverviewDto before, OverviewDto after, int day) {
    return after.getDaily().get(day).getUsers() - before.getDaily().get(day).getUsers();
  }

  // The column holds the time of the server
  private void createdAt(UserEntity user, LocalDateTime vietnamTime) {
    jdbcTemplate.update("update users set created_at = ? where id = ?", vietnamTime
        .atZone(ZoneId.of("Asia/Ho_Chi_Minh")).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime(),
        user.getId());
  }

  private void lock(UserEntity user, LocalDateTime until) {
    user.lock("Spam", LocalDateTime.now(), until, null);
    userRepository.saveAndFlush(user);
  }

  private void join(GroupEntity group, UserEntity user, GroupMemberStatusEnum status) {
    groupMemberRepository.saveAndFlush(GroupMemberEntity.builder().group(group).user(user)
        .role(GroupMemberRoleEnum.MEMBER).status(status).build());
  }
}
