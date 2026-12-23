package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.blocks.BlockedUserResponseDto;
import com.eduSocialMedia.dtos.friends.AdminFriendResponseDto;
import com.eduSocialMedia.dtos.friends.FriendshipStatsResponseDto;

public interface AdminFriendshipService {
  ResponseEntity<ResponseDto<ResponseSpecification<AdminFriendResponseDto>>> findFriends(Long userId,
      Pageable pageable);

  ResponseEntity<ResponseDto<ResponseSpecification<BlockedUserResponseDto>>> findBlocks(Long userId,
      Pageable pageable);

  ResponseEntity<ResponseDto<FriendshipStatsResponseDto>> getStats();
}
