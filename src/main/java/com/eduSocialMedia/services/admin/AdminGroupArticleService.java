package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.BulkResultDto;
import com.eduSocialMedia.dtos.ContentBulkDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleCreateDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleFindDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleResponseDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleUpdateDto;

public interface AdminGroupArticleService {
  ResponseEntity<ResponseDto<GroupArticleResponseDto>> create(GroupArticleCreateDto createDto);

  ResponseEntity<ResponseDto<GroupArticleResponseDto>> update(Long id, GroupArticleUpdateDto updateDto);

  ResponseEntity<ResponseDto<Object>> delete(Long id);

  ResponseEntity<ResponseDto<ResponseSpecification<GroupArticleResponseDto>>> find(GroupArticleFindDto query, Pageable pageable);

  ResponseEntity<ResponseDto<GroupArticleResponseDto>> findById(Long id);

  /** Every article in its own transaction. Checks the permission of the action too, because it depends on the body. */
  ResponseEntity<ResponseDto<BulkResultDto>> bulk(ContentBulkDto dto);
}
