package com.eduSocialMedia.services.client;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.enums.MeetingTrackSourceEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * What hosts do to the people in a running call, and raising one's own hand.
 */
public interface ClientMeetingHostService {
  ResponseEntity<ResponseDto<Object>> mute(String code, Long userId, MeetingTrackSourceEnum source, UserEntity me);

  ResponseEntity<ResponseDto<Object>> muteAll(String code, UserEntity me);

  /**
   * Whoever is removed has to ask to come back. A removed co-host becomes an invitee.
   */
  ResponseEntity<ResponseDto<Object>> remove(String code, Long userId, UserEntity me);

  ResponseEntity<ResponseDto<Object>> addCoHost(String code, Long userId, UserEntity me);

  ResponseEntity<ResponseDto<Object>> removeCoHost(String code, Long userId, UserEntity me);

  ResponseEntity<ResponseDto<Object>> setHand(String code, boolean raised, UserEntity me);

  ResponseEntity<ResponseDto<Object>> lowerHand(String code, Long userId, UserEntity me);

  ResponseEntity<ResponseDto<Object>> lowerAllHands(String code, UserEntity me);
}
