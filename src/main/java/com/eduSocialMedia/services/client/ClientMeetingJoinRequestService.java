package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinRequestResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingJoinRequestService {
  /**
   * Asks the hosts to be let in. A user who needs no approval gets ADMITTED at once and nothing is stored.
   */
  ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> create(String code, UserEntity me);

  ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> findMine(String code, UserEntity me);

  ResponseEntity<ResponseDto<Object>> cancelMine(String code, UserEntity me);

  ResponseEntity<ResponseDto<List<MeetingJoinRequestResponseDto>>> findPending(String code, UserEntity me);

  ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> approve(String code, Long userId, UserEntity me);

  ResponseEntity<ResponseDto<MeetingJoinRequestResponseDto>> deny(String code, Long userId, UserEntity me);

  ResponseEntity<ResponseDto<List<MeetingJoinRequestResponseDto>>> approveAll(String code, UserEntity me);
}
