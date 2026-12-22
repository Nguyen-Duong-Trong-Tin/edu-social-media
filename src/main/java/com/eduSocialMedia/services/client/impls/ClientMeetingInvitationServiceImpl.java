package com.eduSocialMedia.services.client.impls;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingInviteDto;
import com.eduSocialMedia.dtos.meetings.MeetingInviteeResponseDto;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingNotificationService;
import com.eduSocialMedia.services.client.ClientMeetingInvitationService;
import com.eduSocialMedia.utils.MeetingAccessUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Service
public class ClientMeetingInvitationServiceImpl implements ClientMeetingInvitationService {
  private final MeetingRepository meetingRepository;
  private final MeetingParticipantRepository meetingParticipantRepository;
  private final UserRepository userRepository;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingTimeUtil meetingTimeUtil;
  private final MeetingNotificationService meetingNotificationService;

  ClientMeetingInvitationServiceImpl(MeetingRepository meetingRepository,
      MeetingParticipantRepository meetingParticipantRepository, UserRepository userRepository,
      MeetingAccessUtil meetingAccessUtil, MeetingTimeUtil meetingTimeUtil,
      MeetingNotificationService meetingNotificationService) {
    this.meetingRepository = meetingRepository;
    this.meetingParticipantRepository = meetingParticipantRepository;
    this.userRepository = userRepository;
    this.meetingAccessUtil = meetingAccessUtil;
    this.meetingTimeUtil = meetingTimeUtil;
    this.meetingNotificationService = meetingNotificationService;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<List<MeetingInviteeResponseDto>>> invite(String code, MeetingInviteDto inviteDto,
      UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    List<Long> userIds = inviteDto.getUserIds() == null ? List.of() : inviteDto.getUserIds();
    Set<String> emails = inviteDto.getEmails() == null ? Set.of()
        : inviteDto.getEmails().stream().map(ClientMeetingInvitationServiceImpl::normalize)
            .collect(Collectors.toSet());
    if (userIds.isEmpty() && emails.isEmpty()) {
      return ResponseDto.badRequest(List.of("User ids or emails are required"));
    }

    List<UserEntity> usersByEmail = emails.isEmpty() ? List.of()
        : this.userRepository.findAllByLowerCaseEmails(emails);
    // By id: the same person may be given twice, as a user and as an email
    Map<Long, UserEntity> users = new LinkedHashMap<>();
    this.userRepository.findAllById(userIds).forEach(user -> users.put(user.getId(), user));
    usersByEmail.forEach(user -> users.put(user.getId(), user));
    users.values().removeIf(user -> !Boolean.TRUE.equals(user.getIsActive())
        || Boolean.TRUE.equals(user.getIsDeleted()) || user.getId().equals(me.getId())
        || user.getId().equals(meeting.getHost().getId()));

    Set<String> knownEmails = usersByEmail.stream().map(user -> normalize(user.getEmail()))
        .collect(Collectors.toSet());
    List<String> emailsWithoutAccount = emails.stream().filter(email -> !knownEmails.contains(email)).sorted()
        .toList();

    users.keySet().forEach(userId -> this.meetingParticipantRepository.insertInviteeIfAbsent(meeting.getId(),
        userId, this.meetingTimeUtil.now()));
    this.meetingNotificationService.sendInvitations(meeting, users.values(), emailsWithoutAccount, me);

    return ResponseDto.success(users.isEmpty() ? List.of()
        : toDtos(this.meetingParticipantRepository.findAllByMeetingIdAndUserIdInOrderByIdAsc(meeting.getId(),
            users.keySet())));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<MeetingInviteeResponseDto>>> findInvitees(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    return ResponseDto.success(toDtos(this.meetingParticipantRepository.findAllByMeetingIdAndRoleInOrderByIdAsc(
        meeting.getId(), List.of(MeetingParticipantRoleEnum.CO_HOST, MeetingParticipantRoleEnum.INVITEE))));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> removeInvitee(String code, Long userId, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingParticipantEntity participant = this.meetingParticipantRepository
        .findByMeetingIdAndUserId(meeting.getId(), userId).orElse(null);
    if (participant == null || participant.getRole() == MeetingParticipantRoleEnum.HOST) {
      return ResponseDto.notFound("Invitee not found");
    }
    if (participant.getRole() == MeetingParticipantRoleEnum.CO_HOST) {
      return ResponseDto.conflict(List.of("Remove the co-host role first"));
    }
    this.meetingParticipantRepository.delete(participant);
    return ResponseDto.success(null);
  }

  private static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private static List<MeetingInviteeResponseDto> toDtos(List<MeetingParticipantEntity> participants) {
    return participants.stream().map(participant -> {
      UserEntity user = participant.getUser();
      return MeetingInviteeResponseDto.builder()
          .userId(user.getId())
          .fullName(user.getFullName())
          .avatar(user.getAvatar())
          .email(user.getEmail())
          .role(participant.getRole())
          .build();
    }).toList();
  }
}
