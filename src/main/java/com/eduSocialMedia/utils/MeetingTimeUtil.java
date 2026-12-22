package com.eduSocialMedia.utils;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Meeting times are stored without an offset, in meeting.timezone whatever the server's own time zone is.
 */
@Component
public class MeetingTimeUtil {
  private final ZoneId timezone;

  public MeetingTimeUtil(@Value("${meeting.timezone}") String timezone) {
    this.timezone = ZoneId.of(timezone);
  }

  public LocalDateTime now() {
    return LocalDateTime.now(this.timezone);
  }
}
