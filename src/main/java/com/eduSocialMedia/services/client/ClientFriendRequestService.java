package com.eduSocialMedia.services.client;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCountResponseDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestCreateDto;
import com.eduSocialMedia.dtos.friendRequests.FriendRequestResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientFriendRequestService {
  ResponseEntity<ResponseDto<ResponseSpecification<FriendRequestResponseDto>>> findReceived(Pageable pageable,
      UserEntity me);

  ResponseEntity<ResponseDto<ResponseSpecification<FriendRequestResponseDto>>> findSent(Pageable pageable,
      UserEntity me);

  ResponseEntity<ResponseDto<FriendRequestCountResponseDto>> count(UserEntity me);

  ResponseEntity<ResponseDto<RelationshipResponseDto>> create(FriendRequestCreateDto createDto, UserEntity me);

  ResponseEntity<ResponseDto<RelationshipResponseDto>> accept(Long id, UserEntity me);

  ResponseEntity<ResponseDto<Object>> decline(Long id, UserEntity me);

  ResponseEntity<ResponseDto<Object>> cancel(Long id, UserEntity me);
}
