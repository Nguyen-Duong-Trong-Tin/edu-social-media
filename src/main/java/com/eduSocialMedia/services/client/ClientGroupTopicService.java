package com.eduSocialMedia.services.client;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicFindDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicResponseDto;

public interface ClientGroupTopicService {

  ResponseEntity<ResponseDto<ResponseSpecification<GroupTopicResponseDto>>> find(GroupTopicFindDto query, Pageable pageable);

  ResponseEntity<ResponseDto<GroupTopicResponseDto>> findById(Long id);
}
