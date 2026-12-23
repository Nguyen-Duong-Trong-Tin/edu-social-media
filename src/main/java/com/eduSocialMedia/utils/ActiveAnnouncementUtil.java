package com.eduSocialMedia.utils;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.converters.AnnouncementConverter;
import com.eduSocialMedia.dtos.announcements.ActiveAnnouncementDto;
import com.eduSocialMedia.repositories.AnnouncementRepository;

/**
 * The announcements every page asks for, read at most once a minute. A start or an end may show that much later.
 */
@Component
public class ActiveAnnouncementUtil {
  private static final long CACHE_TTL_MS = 60_000;
  private static final int MAX_SHOWN = 3;

  private final AnnouncementRepository announcementRepository;
  private final AnnouncementConverter announcementConverter;
  private final MeetingTimeUtil meetingTimeUtil;
  private volatile Cached cached;

  private record Cached(List<ActiveAnnouncementDto> announcements, long expiresAt) {
  }

  ActiveAnnouncementUtil(AnnouncementRepository announcementRepository, AnnouncementConverter announcementConverter,
      MeetingTimeUtil meetingTimeUtil) {
    this.announcementRepository = announcementRepository;
    this.announcementConverter = announcementConverter;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  public List<ActiveAnnouncementDto> get() {
    long now = System.currentTimeMillis();
    Cached current = this.cached;
    if (current == null || current.expiresAt() <= now) {
      current = new Cached(this.announcementRepository.findShownAt(this.meetingTimeUtil.now(), Limit.of(MAX_SHOWN))
          .stream().map(this.announcementConverter::toActiveAnnouncementDto).toList(), now + CACHE_TTL_MS);
      this.cached = current;
    }
    return current.announcements();
  }

  /** Call it once the change is committed. */
  public void evict() {
    this.cached = null;
  }
}
