package com.eduSocialMedia.services.admin.impls;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.overview.OverviewDto;
import com.eduSocialMedia.enums.OverviewPartEnum;
import com.eduSocialMedia.repositories.AbuseReportRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.services.admin.AdminOverviewService;
import com.eduSocialMedia.utils.CurrentAccountUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.OverviewStatsUtil;
import com.eduSocialMedia.utils.OverviewStatsUtil.Stats;

@Service
public class AdminOverviewServiceImpl implements AdminOverviewService {
  private static final Set<Integer> PERIODS = Set.of(7, 30, 90);
  private static final int EXPIRING_LOCK_HOURS = 24;

  private final OverviewStatsUtil overviewStatsUtil;
  private final AbuseReportRepository abuseReportRepository;
  private final GroupMemberRepository groupMemberRepository;
  private final UserRepository userRepository;
  private final CurrentAccountUtil currentAccountUtil;
  private final MeetingTimeUtil meetingTimeUtil;

  AdminOverviewServiceImpl(OverviewStatsUtil overviewStatsUtil, AbuseReportRepository abuseReportRepository,
      GroupMemberRepository groupMemberRepository, UserRepository userRepository,
      CurrentAccountUtil currentAccountUtil, MeetingTimeUtil meetingTimeUtil) {
    this.overviewStatsUtil = overviewStatsUtil;
    this.abuseReportRepository = abuseReportRepository;
    this.groupMemberRepository = groupMemberRepository;
    this.userRepository = userRepository;
    this.currentAccountUtil = currentAccountUtil;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<OverviewDto>> find(int days) {
    if (!PERIODS.contains(days)) {
      return ResponseDto.badRequest(List.of("Days must be 7, 30 or 90"));
    }

    LocalDateTime now = this.meetingTimeUtil.now();
    LocalDate today = now.toLocalDate();
    List<Stats> users = findStats(today, days, OverviewPartEnum.USERS);
    List<Stats> groups = findStats(today, days, OverviewPartEnum.GROUPS);
    List<Stats> articles = findStats(today, days, OverviewPartEnum.USER_ARTICLES, OverviewPartEnum.GROUP_ARTICLES);
    List<Stats> meetings = findStats(today, days, OverviewPartEnum.MEETINGS);

    LocalDate firstDay = today.minusDays(days - 1L);
    boolean hasDaily = !users.isEmpty() || !articles.isEmpty() || !meetings.isEmpty();
    return ResponseDto.success(OverviewDto.builder()
        .totals(OverviewDto.Totals.builder()
            .users(toTotal(users, firstDay, days))
            .groups(toTotal(groups, firstDay, days))
            .articles(toTotal(articles, firstDay, days))
            .meetings(toTotal(meetings, firstDay, days))
            .build())
        // Not cached: an admin who has just done one of these comes back to see it gone
        .todo(OverviewDto.Todo.builder()
            .openReports(countIfAllowed(PermissionCode.VIEW_ABUSE_REPORTS,
                this.abuseReportRepository::countOpenTargets))
            .pendingMembers(countIfAllowed(PermissionCode.VIEW_GROUPS, this.groupMemberRepository::countPending))
            .expiringLocks(countIfAllowed(PermissionCode.VIEW_USERS,
                () -> this.userRepository.countLocksEnding(now, now.plusHours(EXPIRING_LOCK_HOURS))))
            .build())
        .daily(!hasDaily ? null : firstDay.datesUntil(today.plusDays(1))
            .map(date -> new OverviewDto.Day(date, countOn(users, date), countOn(articles, date),
                countOn(meetings, date)))
            .toList())
        .build());
  }

  // Empty when the account may see none of the parts
  private List<Stats> findStats(LocalDate today, int days, OverviewPartEnum... parts) {
    return Stream.of(parts).filter(part -> this.currentAccountUtil.has(part.getPermission()))
        .map(part -> this.overviewStatsUtil.get(part, today, days)).toList();
  }

  private Long countIfAllowed(String permission, LongSupplier count) {
    return this.currentAccountUtil.has(permission) ? count.getAsLong() : null;
  }

  private static OverviewDto.Total toTotal(List<Stats> stats, LocalDate firstDay, int days) {
    if (stats.isEmpty()) {
      return null;
    }
    long current = sum(stats, firstDay, days);
    long previous = sum(stats, firstDay.minusDays(days), days);
    return new OverviewDto.Total(stats.stream().mapToLong(Stats::total).sum(), current,
        previous == 0 ? null : Math.round((current - previous) * 1000.0 / previous) / 10.0);
  }

  private static long sum(List<Stats> stats, LocalDate from, int days) {
    return LongStream.range(0, days).map(offset -> countOn(stats, from.plusDays(offset))).sum();
  }

  private static Long countOn(List<Stats> stats, LocalDate date) {
    return stats.isEmpty() ? null
        : Long.valueOf(stats.stream().mapToLong(item -> item.byDay().getOrDefault(date, 0L)).sum());
  }
}
