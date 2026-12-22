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
public class RealtimeEventDto {
  private String type;
  private String meetingCode;
  private Object data;
  private String sentAt;

  /**
   * @param type one of RealtimeEventType
   */
  public static RealtimeEventDto of(String type, String meetingCode, Object data, LocalDateTime sentAt) {
    return new RealtimeEventDto(type, meetingCode, data,
        DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(sentAt.truncatedTo(ChronoUnit.SECONDS)));
  }
}
