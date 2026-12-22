package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.GuestAdmissionResponseDto;
import com.eduSocialMedia.dtos.meetings.GuestRequestResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingPublicInfoDto;
import com.eduSocialMedia.enums.MeetingTrackSourceEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * People without an account: they ask with a name, and a host lets them in. They are known by a secret key only.
 */
public interface ClientMeetingGuestService {
  ResponseEntity<ResponseDto<MeetingPublicInfoDto>> findPublicInfo(String code);

  ResponseEntity<ResponseDto<GuestAdmissionResponseDto>> create(String code, String displayName, String ip);

  /**
   * Includes what is needed to enter once a host has admitted the guest.
   */
  ResponseEntity<ResponseDto<GuestAdmissionResponseDto>> findMine(String code, String guestKey);

  ResponseEntity<ResponseDto<Object>> cancelMine(String code, String guestKey);

  ResponseEntity<ResponseDto<List<GuestRequestResponseDto>>> findPending(String code, UserEntity me);

  ResponseEntity<ResponseDto<GuestRequestResponseDto>> approve(String code, Long id, UserEntity me);

  ResponseEntity<ResponseDto<GuestRequestResponseDto>> deny(String code, Long id, UserEntity me);

  /**
   * @param sourceOrNull null means the microphone
   */
  ResponseEntity<ResponseDto<Object>> mute(String code, Long id, MeetingTrackSourceEnum sourceOrNull, UserEntity me);

  ResponseEntity<ResponseDto<Object>> remove(String code, Long id, UserEntity me);
}
