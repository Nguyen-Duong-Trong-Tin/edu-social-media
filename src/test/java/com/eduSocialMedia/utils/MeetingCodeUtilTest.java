package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.eduSocialMedia.repositories.MeetingRepository;

class MeetingCodeUtilTest {
  private final MeetingRepository meetingRepository = mock(MeetingRepository.class);
  private final MeetingCodeUtil meetingCodeUtil = new MeetingCodeUtil(meetingRepository);

  @RepeatedTest(20)
  void generatesCodesInTheExpectedFormat() {
    String code = meetingCodeUtil.generateUniqueCode();

    assertThat(code).matches("^[a-z]{3}-[a-z]{4}-[a-z]{3}$");
    assertThat(meetingCodeUtil.isValid(code)).isTrue();
  }

  @Test
  void retriesWhenTheCodeIsTaken() {
    when(meetingRepository.existsByCode(anyString())).thenReturn(true, true, true, true, false);

    assertThat(meetingCodeUtil.isValid(meetingCodeUtil.generateUniqueCode())).isTrue();
    verify(meetingRepository, times(5)).existsByCode(anyString());
  }

  @Test
  void givesUpAfterFiveTakenCodes() {
    when(meetingRepository.existsByCode(anyString())).thenReturn(true);

    assertThatThrownBy(meetingCodeUtil::generateUniqueCode).isInstanceOf(IllegalStateException.class);
    verify(meetingRepository, times(5)).existsByCode(anyString());
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = { "", "abcdefghij", "ABC-defg-hij", "abc-defg-hi", "abc-defg-hij\n", "ab1-defg-hij",
      " abc-defg-hij" })
  void rejectsMalformedCodes(String code) {
    assertThat(meetingCodeUtil.isValid(code)).isFalse();
  }

  @RepeatedTest(20)
  void roomSuffixIsSixLowercaseLettersOrDigits() {
    assertThat(meetingCodeUtil.randomRoomSuffix()).matches("^[a-z0-9]{6}$");
  }
}
