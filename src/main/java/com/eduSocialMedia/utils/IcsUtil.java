package com.eduSocialMedia.utils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Builds calendar files (iCalendar, RFC 5545) for scheduled meetings.
 */
@Component
public class IcsUtil {
  public static final String REQUEST = "REQUEST";
  public static final String CANCEL = "CANCEL";

  private static final DateTimeFormatter UTC_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
  private static final String LINE_END = "\r\n";
  private static final int MAX_LINE_BYTES = 75;

  private final MeetingConverter meetingConverter;
  private final MeetingTimeUtil meetingTimeUtil;

  public IcsUtil(MeetingConverter meetingConverter, MeetingTimeUtil meetingTimeUtil) {
    this.meetingConverter = meetingConverter;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  /**
   * Calendars match updates by UID and keep the highest sequence.
   *
   * @param method REQUEST to invite or update, CANCEL to cancel
   */
  public String build(MeetingEntity meeting, UserEntity organizer, List<String> attendeeEmails, String method,
      int sequence) {
    String joinUrl = this.meetingConverter.joinUrlOf(meeting);
    String description = meeting.getDescription() == null || meeting.getDescription().isBlank() ? joinUrl
        : meeting.getDescription() + "\n\n" + joinUrl;

    List<String> lines = new ArrayList<>();
    lines.add("BEGIN:VCALENDAR");
    lines.add("PRODID:-//EduSocial//EduMeet//VI");
    lines.add("VERSION:2.0");
    lines.add("CALSCALE:GREGORIAN");
    lines.add("METHOD:" + method);
    lines.add("BEGIN:VEVENT");
    lines.add("UID:" + meeting.getCode() + "@edusocial");
    lines.add("SEQUENCE:" + sequence);
    lines.add("DTSTAMP:" + toUtc(this.meetingTimeUtil.now()));
    lines.add("DTSTART:" + toUtc(meeting.getScheduledStartAt()));
    lines.add("DTEND:" + toUtc(meeting.getScheduledEndAt()));
    lines.add("SUMMARY:" + escape(meeting.getTitle()));
    lines.add("DESCRIPTION:" + escape(description));
    lines.add("LOCATION:" + escape(joinUrl));
    lines.add("URL:" + joinUrl);
    lines.add("ORGANIZER;CN=" + quote(organizer.getFullName()) + ":mailto:" + organizer.getEmail());
    for (String email : attendeeEmails) {
      lines.add("ATTENDEE;CN=" + quote(email) + ";RSVP=TRUE:mailto:" + email);
    }
    lines.add("STATUS:" + (CANCEL.equals(method) ? "CANCELLED" : "CONFIRMED"));
    lines.add("END:VEVENT");
    lines.add("END:VCALENDAR");

    StringBuilder ics = new StringBuilder();
    lines.forEach(line -> appendFolded(ics, line));
    return ics.toString();
  }

  private String toUtc(LocalDateTime time) {
    return UTC_TIME.format(this.meetingTimeUtil.atZone(time).withZoneSameInstant(ZoneOffset.UTC));
  }

  private static String escape(String text) {
    return text.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replaceAll("\\R", "\\\\n");
  }

  // Parameter values have no escape for quotes and line breaks
  private static String quote(String value) {
    return "\"" + value.replace('"', '\'').replaceAll("\\p{Cntrl}", " ") + "\"";
  }

  /**
   * Splits lines longer than 75 bytes, never inside a character. Continuation lines start with a space.
   */
  private static void appendFolded(StringBuilder ics, String line) {
    int lineBytes = 0;
    for (int i = 0; i < line.length();) {
      int codePoint = line.codePointAt(i);
      String character = Character.toString(codePoint);
      int size = character.getBytes(StandardCharsets.UTF_8).length;
      if (lineBytes + size > MAX_LINE_BYTES) {
        ics.append(LINE_END).append(' ');
        lineBytes = 1;
      }
      ics.append(character);
      lineBytes += size;
      i += character.length();
    }
    ics.append(LINE_END);
  }
}
