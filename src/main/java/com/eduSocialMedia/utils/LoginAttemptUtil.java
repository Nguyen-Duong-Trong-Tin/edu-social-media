package com.eduSocialMedia.utils;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * In-memory throttling of login and register attempts (kept per app instance, cleared on restart).
 * - Login: 5 failures within 15 minutes for the same IP + login name block that pair for 15 minutes.
 * A successful login clears the counter.
 * - Register: at most 10 attempts per IP per hour.
 */
@Component
public class LoginAttemptUtil {
  // Account logins through /v1/auth/login and /v1/admin/auth/login share a counter: same accounts table
  public static final String ACCOUNT_SCOPE = "ACCOUNT";
  public static final String USER_SCOPE = "USER";

  private static final int MAX_LOGIN_FAILURES = 5;
  private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
  private static final Duration LOGIN_BLOCK = Duration.ofMinutes(15);
  private static final int MAX_REGISTRATIONS = 10;
  private static final Duration REGISTER_WINDOW = Duration.ofHours(1);
  // Past this many tracked keys, expired ones are purged so spraying random names cannot grow memory forever
  private static final int CLEANUP_THRESHOLD = 10_000;

  private final Map<String, Attempts> loginFailures = new ConcurrentHashMap<>();
  private final Map<String, Attempts> registrations = new ConcurrentHashMap<>();

  private record Attempts(int count, Instant windowStart, Instant blockedUntil) {
  }

  public String loginKey(String scope, String ip, String loginName) {
    return scope + "|" + ip + "|" + (loginName == null ? "" : loginName.trim().toLowerCase());
  }

  /**
   * How long the key is still blocked, or null if it may try to log in.
   */
  public Duration getLoginBlockedFor(String key) {
    Attempts attempts = this.loginFailures.get(key);
    return attempts == null ? null : remainingBlock(attempts, Instant.now());
  }

  public void recordLoginFailure(String key) {
    Instant now = Instant.now();
    this.loginFailures.compute(key, (k, current) -> {
      if (current == null || isExpired(current, now, LOGIN_WINDOW)) {
        current = new Attempts(0, now, null);
      }
      int count = current.count() + 1;
      Instant blockedUntil = count >= MAX_LOGIN_FAILURES ? now.plus(LOGIN_BLOCK) : null;
      return new Attempts(count, current.windowStart(), blockedUntil);
    });
    purgeExpired(this.loginFailures, now, LOGIN_WINDOW);
  }

  public void resetLogin(String key) {
    this.loginFailures.remove(key);
  }

  /**
   * Counts a register attempt from the IP. Returns how long it must wait when over the limit, otherwise null.
   */
  public Duration recordRegistration(String ip) {
    Instant now = Instant.now();
    Attempts attempts = this.registrations.compute(ip, (k, current) -> {
      if (current == null || isExpired(current, now, REGISTER_WINDOW)) {
        current = new Attempts(0, now, null);
      }
      int count = current.count() + 1;
      Instant blockedUntil = count > MAX_REGISTRATIONS ? current.windowStart().plus(REGISTER_WINDOW) : null;
      return new Attempts(count, current.windowStart(), blockedUntil);
    });
    purgeExpired(this.registrations, now, REGISTER_WINDOW);
    return remainingBlock(attempts, now);
  }

  /**
   * Whole minutes to show in a "try again in N minutes" message (at least 1).
   */
  public static long minutesLeft(Duration duration) {
    return Math.max(1, (duration.toSeconds() + 59) / 60);
  }

  private Duration remainingBlock(Attempts attempts, Instant now) {
    if (attempts.blockedUntil() == null || !now.isBefore(attempts.blockedUntil())) {
      return null;
    }
    return Duration.between(now, attempts.blockedUntil());
  }

  // A block lasts until blockedUntil; otherwise the counter lives for one window from its first attempt
  private boolean isExpired(Attempts attempts, Instant now, Duration window) {
    Instant end = attempts.blockedUntil() != null ? attempts.blockedUntil() : attempts.windowStart().plus(window);
    return !now.isBefore(end);
  }

  private void purgeExpired(Map<String, Attempts> attempts, Instant now, Duration window) {
    if (attempts.size() > CLEANUP_THRESHOLD) {
      attempts.entrySet().removeIf(entry -> isExpired(entry.getValue(), now, window));
    }
  }
}
