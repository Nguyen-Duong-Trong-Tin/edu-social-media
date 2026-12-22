package com.eduSocialMedia.services.impls;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.eduSocialMedia.services.MailService;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MailServiceImpl implements MailService {
  private static final String SENDER_NAME = "EduMeet";

  private final JavaMailSender mailSender;
  private final String from;

  MailServiceImpl(JavaMailSender mailSender, @Value("${edu_social_media.mail.from}") String from) {
    this.mailSender = mailSender;
    this.from = from;
  }

  @Override
  @Async("mailExecutor")
  public void sendHtml(String to, String subject, String html, String icsContentOrNull, String icsMethodOrNull) {
    try {
      MimeMessage message = this.mailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, icsContentOrNull != null,
          StandardCharsets.UTF_8.name());
      helper.setFrom(this.from, SENDER_NAME);
      helper.setTo(to);
      // A line break would start another header
      helper.setSubject(subject.replaceAll("\\R", " "));
      helper.setText(html, true);
      if (icsContentOrNull != null) {
        helper.addAttachment("invite.ics", new ByteArrayResource(icsContentOrNull.getBytes(StandardCharsets.UTF_8)),
            "text/calendar; charset=UTF-8; method=" + icsMethodOrNull);
      }
      this.mailSender.send(message);
    } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
      log.error("Could not send a mail to {}: {}", to, ex.toString());
    }
  }
}
