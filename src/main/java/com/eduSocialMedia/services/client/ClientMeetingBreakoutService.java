package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomResponseDto;
import com.eduSocialMedia.dtos.meetings.BreakoutRoomsCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingJoinResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Splits the people of the running session over breakout rooms, each a LiveKit room of its own.
 */
public interface ClientMeetingBreakoutService {
  /**
   * Suggests how to split the people without host rights who are in the main room. Saves nothing.
   */
  ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> shuffle(String code, int roomCount, UserEntity me);

  /**
   * Opens the rooms and tells people which one is theirs. Users who are not in the main room are left out.
   */
  ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> open(String code, BreakoutRoomsCreateDto createDto,
      UserEntity me);

  ResponseEntity<ResponseDto<List<BreakoutRoomResponseDto>>> find(String code, UserEntity me);

  /**
   * Hosts may enter every room, others only theirs.
   */
  ResponseEntity<ResponseDto<MeetingJoinResponseDto>> join(String code, Long id, UserEntity me);

  ResponseEntity<ResponseDto<Object>> close(String code, UserEntity me);

  /**
   * Asks the hosts to come to the user's breakout room.
   */
  ResponseEntity<ResponseDto<Object>> askForHelp(String code, UserEntity me);
}
