package com.eduSocialMedia.dtos.realtime;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class SocialEventDto {
  private String type;
  private Object data;
  private String sentAt;

  /**
   * @param type one of SocialEventType
   */
  public static SocialEventDto of(String type, Object data, LocalDateTime sentAt) {
    return new SocialEventDto(type, data,
        DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(sentAt.truncatedTo(ChronoUnit.SECONDS)));
  }
}
