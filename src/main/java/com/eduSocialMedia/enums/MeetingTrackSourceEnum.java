package com.eduSocialMedia.enums;

import java.util.List;

/**
 * What a host can turn off for somebody.
 */
public enum MeetingTrackSourceEnum {
  MICROPHONE("microphone"),
  CAMERA("camera"),
  SCREEN_SHARE("screen_share", "screen_share_audio");

  private final List<String> livekitSources;

  MeetingTrackSourceEnum(String... livekitSources) {
    this.livekitSources = List.of(livekitSources);
  }

  public List<String> getLivekitSources() {
    return this.livekitSources;
  }
}
