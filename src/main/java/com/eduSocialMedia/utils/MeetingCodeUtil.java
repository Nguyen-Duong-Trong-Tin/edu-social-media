package com.eduSocialMedia.utils;

import java.security.SecureRandom;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.repositories.MeetingRepository;

/**
 * Meeting codes (xxx-xxxx-xxx) and the random part of LiveKit room names.
 */
@Component
public class MeetingCodeUtil {
  private static final Pattern CODE_PATTERN = Pattern.compile("[a-z]{3}-[a-z]{4}-[a-z]{3}");
  private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz";
  private static final String LETTERS_AND_DIGITS = LETTERS + "0123456789";
  private static final int MAX_ATTEMPTS = 5;
  private static final int ROOM_SUFFIX_LENGTH = 6;

  private final SecureRandom random = new SecureRandom();
  private final MeetingRepository meetingRepository;

  public MeetingCodeUtil(MeetingRepository meetingRepository) {
    this.meetingRepository = meetingRepository;
  }

  public String generateUniqueCode() {
    for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
      String code = randomString(LETTERS, 3) + "-" + randomString(LETTERS, 4) + "-" + randomString(LETTERS, 3);
      if (!this.meetingRepository.existsByCode(code)) {
        return code;
      }
    }
    throw new IllegalStateException("Could not generate a unique meeting code after " + MAX_ATTEMPTS + " attempts");
  }

  public boolean isValid(String code) {
    return code != null && CODE_PATTERN.matcher(code).matches();
  }

  public String randomRoomSuffix() {
    return randomString(LETTERS_AND_DIGITS, ROOM_SUFFIX_LENGTH);
  }

  private String randomString(String alphabet, int length) {
    StringBuilder result = new StringBuilder(length);
    for (int i = 0; i < length; i++) {
      result.append(alphabet.charAt(this.random.nextInt(alphabet.length())));
    }
    return result.toString();
  }
}
