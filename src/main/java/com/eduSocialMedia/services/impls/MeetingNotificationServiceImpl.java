package com.eduSocialMedia.services.impls;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.RealtimeEventType;
import com.eduSocialMedia.dtos.realtime.MeetingEventData;
import com.eduSocialMedia.dtos.realtime.RealtimeEventDto;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MailService;
import com.eduSocialMedia.services.MeetingNotificationService;
import com.eduSocialMedia.services.RealtimeService;
import com.eduSocialMedia.utils.IcsUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingMailUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.TransactionUtil;

@Service
public class MeetingNotificationServiceImpl implements MeetingNotificationService {
  private static final List<MeetingParticipantRoleEnum> GUEST_ROLES = List.of(MeetingParticipantRoleEnum.CO_HOST,
      MeetingParticipantRoleEnum.INVITEE);
  private static final String REGISTER_NOTE = "Bạn cần đăng ký tài khoản bằng email này để tham gia.";

  private final MeetingRepository meetingRepository;
  private final MeetingParticipantRepository meetingParticipantRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final IcsUtil icsUtil;
  private final MeetingMailUtil meetingMailUtil;
  private final MailService mailService;
  private final RealtimeService realtimeService;

  MeetingNotificationServiceImpl(MeetingRepository meetingRepository,
      MeetingParticipantRepository meetingParticipantRepository, MeetingAccessUtil meetingAccessUtil,
      MeetingTimeUtil meetingTimeUtil, IcsUtil icsUtil, MeetingMailUtil meetingMailUtil, MailService mailService,
      RealtimeService realtimeService) {
    this.meetingRepository = meetingRepository;
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.icsUtil = icsUtil;
    this.meetingMailUtil = meetingMailUtil;
    this.mailService = mailService;
    this.realtimeService = realtimeService;
  }

  @Override
  public void sendInvitations(MeetingEntity meeting, Collection<UserEntity> users,
      Collection<String> emailsWithoutAccount, UserEntity invitedBy) {
    this.realtimeService.sendToUsers(users.stream().map(UserEntity::getId).toList(),
        event(RealtimeEventType.MEETING_INVITED, meeting, new MeetingEventData.Invited(meeting.getTitle(),
            meeting.getScheduledStartAt(), invitedBy.getFullName())));

    String subject = "Lời mời họp: " + meeting.getTitle();
    String heading = invitedBy.getFullName() + " mời bạn tham gia cuộc họp";
    String icsMethod = meeting.getScheduledStartAt() == null ? null : IcsUtil.REQUEST;
    String html = this.meetingMailUtil.build(meeting, heading, null, true);
    users.forEach(user -> mail(meeting, user.getEmail(), subject, html, icsMethod));
    if (!emailsWithoutAccount.isEmpty()) {
      String htmlWithNote = this.meetingMailUtil.build(meeting, heading, REGISTER_NOTE, true);
      emailsWithoutAccount.forEach(email -> mail(meeting, email, subject, htmlWithNote, icsMethod));
    }
  }

  @Override
  public void sendUpdate(MeetingEntity meeting) {
    if (isUpcoming(meeting)) {
      String html = this.meetingMailUtil.build(meeting, "Cuộc họp đã được cập nhật", null, true);
      mailGuests(meeting, "Cập nhật lịch họp: " + meeting.getTitle(), html, IcsUtil.REQUEST);
    }
  }

  @Override
  public void sendCancellation(MeetingEntity meeting) {
    if (isUpcoming(meeting)) {
      String html = this.meetingMailUtil.build(meeting, "Cuộc họp đã bị huỷ", null, false);
      mailGuests(meeting, "Đã huỷ cuộc họp: " + meeting.getTitle(), html, IcsUtil.CANCEL);
    }
  }

  @Override
  @Transactional
  public void sendReminder(MeetingEntity meeting) {
    if (this.meetingRepository.markReminderSent(meeting.getId(), this.meetingTimeUtil.now()) == 0) {
      return;
    }
    List<UserEntity> guests = findGuests(meeting);

    Set<Long> userIds = new LinkedHashSet<>(this.meetingAccessUtil.findAudienceUserIds(meeting));
    userIds.add(meeting.getHost().getId());
    guests.forEach(guest -> userIds.add(guest.getId()));
    this.realtimeService.sendToUsers(userIds, event(RealtimeEventType.MEETING_REMINDER, meeting,
        new MeetingEventData.Reminder(meeting.getTitle(), meeting.getScheduledStartAt())));

    String subject = "Sắp diễn ra: " + meeting.getTitle();
    String html = this.meetingMailUtil.build(meeting, "Cuộc họp sẽ bắt đầu sau ít phút nữa", null, true);
    mail(meeting, meeting.getHost().getEmail(), subject, html, null);
    guests.forEach(guest -> mail(meeting, guest.getEmail(), subject, html, null));
  }

  private void mailGuests(MeetingEntity meeting, String subject, String html, String icsMethod) {
    findGuests(meeting).forEach(guest -> mail(meeting, guest.getEmail(), subject, html, icsMethod));
  }

  /**
   * The calendar file names only its receiver, so that guests do not learn each other's addresses.
   */
  private void mail(MeetingEntity meeting, String to, String subject, String html, String icsMethodOrNull) {
    String ics = icsMethodOrNull == null ? null
        : this.icsUtil.build(meeting, meeting.getHost(), List.of(to), icsMethodOrNull, meeting.getIcsSequence());
    TransactionUtil.runAfterCommit(() -> this.mailService.sendHtml(to, subject, html, ics, icsMethodOrNull));
  }

  private List<UserEntity> findGuests(MeetingEntity meeting) {
    return this.meetingParticipantRepository.findAllByMeetingIdAndRoleInOrderByIdAsc(meeting.getId(), GUEST_ROLES)
        .stream()
        .map(MeetingParticipantEntity::getUser)
        .filter(user -> Boolean.TRUE.equals(user.getIsActive()) && !Boolean.TRUE.equals(user.getIsDeleted()))
        .toList();
  }

  private boolean isUpcoming(MeetingEntity meeting) {
    return meeting.getScheduledEndAt() != null && meeting.getScheduledEndAt().isAfter(this.meetingTimeUtil.now());
  }

  private RealtimeEventDto event(String type, MeetingEntity meeting, Object data) {
    return RealtimeEventDto.of(type, meeting.getCode(), data, this.meetingTimeUtil.now());
  }
}
