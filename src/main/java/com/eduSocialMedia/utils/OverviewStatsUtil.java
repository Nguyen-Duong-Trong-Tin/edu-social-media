package com.eduSocialMedia.utils;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.OverviewPartEnum;
import com.eduSocialMedia.repositories.OverviewRepository;

/**
 * The numbers of the overview, the same for every account. Kept for a minute; who may see them is for the caller to
 * check, before asking.
 */
@Component
public class OverviewStatsUtil {
  private static final long CACHE_TTL_MS = 60_000;

  private final OverviewRepository overviewRepository;
  private final MeetingTimeUtil meetingTimeUtil;
  private final Map<Key, CachedStats> cache = new ConcurrentHashMap<>();

  /**
   * @param byDay also covers the period before, days without any are missing
   */
  public record Stats(long total, Map<LocalDate, Long> byDay) {
  }

  // With the day, because the period moves at midnight
  private record Key(OverviewPartEnum part, LocalDate today, int days) {
  }

  private record CachedStats(Stats stats, long expiresAt) {
  }

  public OverviewStatsUtil(OverviewRepository overviewRepository, MeetingTimeUtil meetingTimeUtil) {
    this.overviewRepository = overviewRepository;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  public Stats get(OverviewPartEnum part, LocalDate today, int days) {
    long now = System.currentTimeMillis();
    this.cache.values().removeIf(cached -> cached.expiresAt() <= now);
    Key key = new Key(part, today, days);
    CachedStats cached = this.cache.get(key);
    if (cached != null) {
      return cached.stats();
    }

    Stats stats = new Stats(this.overviewRepository.count(part), this.overviewRepository.countByDay(part,
        today.minusDays(2L * days - 1), this.meetingTimeUtil.getTimezone()));
    this.cache.put(key, new CachedStats(stats, now + CACHE_TTL_MS));
    return stats;
  }
}
