package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingInviteDto;
import com.eduSocialMedia.dtos.meetings.MeetingInviteeResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingInvitationService {
  /**
   * Invites users and email addresses. The response lists the invited people who have an account.
   */
  ResponseEntity<ResponseDto<List<MeetingInviteeResponseDto>>> invite(String code, MeetingInviteDto inviteDto, UserEntity me);

  /**
   * Co-hosts and invitees.
   */
  ResponseEntity<ResponseDto<List<MeetingInviteeResponseDto>>> findInvitees(String code, UserEntity me);

  ResponseEntity<ResponseDto<Object>> removeInvitee(String code, Long userId, UserEntity me);
}
