package com.eduSocialMedia.utils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.TimeUnit;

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

  public ZoneId getTimezone() {
    return this.timezone;
  }

  public ZonedDateTime atZone(LocalDateTime time) {
    return time.atZone(this.timezone);
  }

  public LocalDateTime now() {
    return LocalDateTime.now(this.timezone);
  }

  /**
   * Converts a LiveKit timestamp. Depending on the field and version they are in epoch seconds, milliseconds or
   * nanoseconds; the magnitude tells which, for any date between 1973 and 5138.
   */
  public LocalDateTime fromEpoch(long epoch) {
    long nanos;
    if (epoch < 100_000_000_000L) {
      nanos = TimeUnit.SECONDS.toNanos(epoch);
    } else if (epoch < 100_000_000_000_000L) {
      nanos = TimeUnit.MILLISECONDS.toNanos(epoch);
    } else {
      nanos = epoch;
    }
    return LocalDateTime.ofInstant(Instant.ofEpochSecond(0, nanos), this.timezone);
  }
}
