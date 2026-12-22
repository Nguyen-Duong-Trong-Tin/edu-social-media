package com.eduSocialMedia.utils;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

/**
 * Numbers the states sent to browsers, which can arrive in another order. Take the number before reading the state:
 * the state with the highest number then holds every change made before it.
 */
@Component
public class StateVersionUtil {
  // Starts at the clock, to stay above the numbers given before a restart
  private final AtomicLong last = new AtomicLong(System.currentTimeMillis() * 1_000);

  public long next() {
    return this.last.incrementAndGet();
  }
}
