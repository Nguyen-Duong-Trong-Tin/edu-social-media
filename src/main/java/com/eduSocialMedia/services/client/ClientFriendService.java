package com.eduSocialMedia.services.client;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.friends.FriendResponseDto;
import com.eduSocialMedia.dtos.friends.FriendSuggestionResponseDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.repositories.entities.UserEntity;

public interface ClientFriendService {
  ResponseEntity<ResponseDto<ResponseSpecification<FriendResponseDto>>> find(Long userId, String keyword,
      Pageable pageable, UserEntity me);

  ResponseEntity<ResponseDto<Object>> unfriend(Long userId, UserEntity me);

  ResponseEntity<ResponseDto<ResponseSpecification<UserBriefResponseDto>>> findMutual(Long userId, Pageable pageable,
      UserEntity me);

  ResponseEntity<ResponseDto<RelationshipResponseDto>> getRelationship(Long userId, UserEntity me);

  ResponseEntity<ResponseDto<List<RelationshipResponseDto>>> getRelationships(List<Long> userIds, UserEntity me);

  ResponseEntity<ResponseDto<List<FriendSuggestionResponseDto>>> findSuggestions(Integer limit, UserEntity me);

  ResponseEntity<ResponseDto<Object>> dismissSuggestion(Long userId, UserEntity me);
}
