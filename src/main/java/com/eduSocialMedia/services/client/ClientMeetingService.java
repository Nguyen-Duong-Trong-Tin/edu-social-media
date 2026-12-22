package com.eduSocialMedia.services.client;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingUpdateDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientMeetingService {
  ResponseEntity<ResponseDto<MeetingResponseDto>> create(MeetingCreateDto createDto, UserEntity me);

  ResponseEntity<ResponseDto<ResponseSpecification<MeetingResponseDto>>> find(MeetingFindDto query,
      Pageable pageable, UserEntity me);

  /**
   * Open to every logged-in user who has the code, even when they may not join: the waiting screen needs it.
   */
  ResponseEntity<ResponseDto<MeetingDetailResponseDto>> findByCode(String code, UserEntity me);

  ResponseEntity<ResponseDto<MeetingResponseDto>> update(String code, MeetingUpdateDto updateDto, UserEntity me);

  ResponseEntity<ResponseDto<Object>> delete(String code, UserEntity me);
}
