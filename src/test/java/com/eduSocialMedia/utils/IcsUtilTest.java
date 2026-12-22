package com.eduSocialMedia.utils;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.eduSocialMedia.configs.ModelMapperConfig;
import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

class IcsUtilTest {
  private final IcsUtil icsUtil = new IcsUtil(
      new MeetingConverter(new ModelMapperConfig().modelMapper(), "http://localhost:5173"),
      new MeetingTimeUtil("Asia/Ho_Chi_Minh"));
  private final UserEntity organizer = UserEntity.builder().fullName("Cô \"Ánh\"; A:B").email("anh@t.vn").build();

  @Test
  void writesTimesInUtcAndTheMeetingLink() {
    String ics = icsUtil.build(meeting("Toán 12A", null), organizer, List.of("a@t.vn", "b@t.vn"), IcsUtil.REQUEST, 3);

    assertThat(ics).startsWith("BEGIN:VCALENDAR\r\nPRODID:-//EduSocial//EduMeet//VI\r\nVERSION:2.0\r\n")
        .endsWith("END:VEVENT\r\nEND:VCALENDAR\r\n")
        .containsPattern("DTSTAMP:\\d{8}T\\d{6}Z\r\n");
    assertThat(ics.split("\r\n")).contains("METHOD:REQUEST", "UID:abc-defg-hij@edusocial", "SEQUENCE:3",
        "DTSTART:20261220T120000Z", "DTEND:20261220T173000Z", "SUMMARY:Toán 12A", "STATUS:CONFIRMED",
        "DESCRIPTION:http://localhost:5173/meet/abc-defg-hij", "URL:http://localhost:5173/meet/abc-defg-hij",
        "ORGANIZER;CN=\"Cô 'Ánh'; A:B\":mailto:anh@t.vn", "ATTENDEE;CN=\"a@t.vn\";RSVP=TRUE:mailto:a@t.vn",
        "ATTENDEE;CN=\"b@t.vn\";RSVP=TRUE:mailto:b@t.vn");
  }

  @Test
  void cancels() {
    assertThat(icsUtil.build(meeting("Toán", null), organizer, List.of("a@t.vn"), IcsUtil.CANCEL, 4).split("\r\n"))
        .contains("METHOD:CANCEL", "STATUS:CANCELLED", "SEQUENCE:4");
  }

  @Test
  void escapesTextSoItCannotAddProperties() {
    String ics = icsUtil.build(meeting("a\\b, c; d\r\nSTATUS:X", "x\ny"), organizer, List.of(), IcsUtil.REQUEST, 0);

    assertThat(ics).contains("SUMMARY:a\\\\b\\, c\\; d\\nSTATUS:X\r\n").contains("DESCRIPTION:x\\ny\\n\\nhttp:");
  }

  @Test
  void foldsLongLinesWithoutBreakingCharacters() {
    String title = "Ôn tập kiểm tra học kỳ 📚 ".repeat(12).trim();
    String ics = icsUtil.build(meeting(title, null), organizer, List.of(), IcsUtil.REQUEST, 0);

    assertThat(ics.split("\r\n")).allSatisfy(
        line -> assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75));
    assertThat(ics.replace("\r\n ", "")).contains("SUMMARY:" + title + "\r\n");
  }

  private static MeetingEntity meeting(String title, String description) {
    return MeetingEntity.builder().code("abc-defg-hij").title(title).description(description)
        .scheduledStartAt(LocalDateTime.of(2026, 12, 20, 19, 0))
        .scheduledEndAt(LocalDateTime.of(2026, 12, 21, 0, 30)).build();
  }
}
