package com.eduSocialMedia.utils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import com.eduSocialMedia.converters.MeetingConverter;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

/**
 * The HTML of the mails about a meeting.
 */
@Component
public class MeetingMailUtil {
  private static final Locale VIETNAMESE = Locale.of("vi", "VN");
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", VIETNAMESE);
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", VIETNAMESE);
  private static final DateTimeFormatter OFFSET = DateTimeFormatter.ofPattern("O", VIETNAMESE);

  private final MeetingConverter meetingConverter;
  private final MeetingTimeUtil meetingTimeUtil;

  public MeetingMailUtil(MeetingConverter meetingConverter, MeetingTimeUtil meetingTimeUtil) {
    this.meetingConverter = meetingConverter;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  /**
   * Needs the host to be loaded.
   *
   * @param withLink false for a canceled meeting
   */
  public String build(MeetingEntity meeting, String heading, String noteOrNull, boolean withLink) {
    StringBuilder rows = new StringBuilder();
    if (meeting.getScheduledStartAt() != null) {
      rows.append(row("Thời gian", formatSchedule(meeting)));
    }
    rows.append(row("Người tổ chức", meeting.getHost().getFullName()));
    if (withLink) {
      rows.append(row("Mã cuộc họp", meeting.getCode()));
    }

    String joinUrl = escape(this.meetingConverter.joinUrlOf(meeting));
    String button = !withLink ? "" : """
        <p style="margin:24px 0"><a href="%1$s" style="background:#1a73e8;color:#ffffff;padding:12px 24px;\
        border-radius:24px;text-decoration:none;font-weight:bold;display:inline-block">Tham gia cuộc họp</a></p>
        <p style="color:#5f6368;font-size:13px">Hoặc mở liên kết: <a href="%1$s">%1$s</a></p>
        """.formatted(joinUrl);
    String note = noteOrNull == null ? ""
        : "<p style=\"background:#fef7e0;padding:12px;border-radius:8px\">" + escape(noteOrNull)
            + "</p>";

    return page(meeting, heading, "<table style=\"border-collapse:collapse\">" + rows + "</table>\n" + note + button);
  }

  /**
   * @param markdown the AI notes of a session
   */
  public String buildNotes(MeetingEntity meeting, LocalDateTime sessionStartedAt, String markdown) {
    ZonedDateTime start = this.meetingTimeUtil.atZone(sessionStartedAt);
    return page(meeting, "Ghi chú cuộc họp lúc " + TIME.format(start) + ", " + DATE.format(start),
        MarkdownUtil.toMailHtml(markdown)
            + "<p style=\"color:#5f6368;font-size:13px\">Ghi chú do AI tạo nên có thể có sai sót.</p>");
  }

  private static String page(MeetingEntity meeting, String heading, String contentHtml) {
    return """
        <!DOCTYPE html>
        <html lang="vi"><body style="margin:0;padding:24px;background:#f1f3f4;font-family:Arial,sans-serif;color:#202124">
        <div style="max-width:560px;margin:0 auto;background:#ffffff;border-radius:12px;padding:32px">
        <p style="margin:0;color:#5f6368">%s</p>
        <h2 style="margin:8px 0 16px">%s</h2>
        %s
        <p style="color:#5f6368;font-size:12px;margin:24px 0 0">Thư tự động từ EduMeet.</p>
        </div></body></html>
        """.formatted(escape(heading), escape(meeting.getTitle()), contentHtml);
  }

  private String formatSchedule(MeetingEntity meeting) {
    ZonedDateTime start = this.meetingTimeUtil.atZone(meeting.getScheduledStartAt());
    ZonedDateTime end = this.meetingTimeUtil.atZone(meeting.getScheduledEndAt());
    String offset = " (" + OFFSET.format(start) + ")";
    if (end.toLocalDate().equals(start.toLocalDate())) {
      return TIME.format(start) + " – " + TIME.format(end) + ", " + DATE.format(start) + offset;
    }
    return TIME.format(start) + " " + DATE.format(start) + " – " + TIME.format(end) + " " + DATE.format(end) + offset;
  }

  private static String row(String label, String value) {
    return "<tr><td style=\"padding:4px 16px 4px 0;color:#5f6368\">" + label + "</td><td style=\"padding:4px 0\">"
        + escape(value) + "</td></tr>";
  }

  // With UTF-8 only the special characters are escaped, not every accented letter
  private static String escape(String text) {
    return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
  }
}
