package com.eduSocialMedia.services.client.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupArticleConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleFindDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleResponseDto;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.services.client.ClientGroupArticleService;

@Service
public class ClientGroupArticleServiceImpl implements ClientGroupArticleService {
  private final GroupArticleConverter groupArticleConverter;
  private final GroupArticleRepository groupArticleRepository;

  ClientGroupArticleServiceImpl(GroupArticleConverter groupArticleConverter,
      GroupArticleRepository groupArticleRepository) {
    this.groupArticleConverter = groupArticleConverter;
    this.groupArticleRepository = groupArticleRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupArticleResponseDto>>> find(GroupArticleFindDto query,
      Pageable pageable) {
    // A filter for hidden ones would reveal them
    query.setIsActive(null);
    Specification<GroupArticleEntity> spec = this.groupArticleRepository.hasCriteria(query)
        .and(this.groupArticleRepository.isVisible());
    Page<GroupArticleEntity> pageResult = this.groupArticleRepository.findAll(spec, pageable);

    List<GroupArticleEntity> items = pageResult.getContent();

    List<GroupArticleResponseDto> responseDtos = items.stream()
        .map(item -> this.groupArticleConverter.toGroupArticleResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(pageResult, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> findById(Long id) {
    GroupArticleEntity entity = this.groupArticleRepository.findVisibleById(id).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Group article not found");
    }

    GroupArticleResponseDto responseDto = this.groupArticleConverter.toGroupArticleResponseDto(entity);
    return ResponseDto.success(responseDto);
  }
}
