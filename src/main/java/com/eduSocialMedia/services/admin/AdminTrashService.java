package com.eduSocialMedia.services.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.trash.TrashItemDto;
import com.eduSocialMedia.enums.TrashTypeEnum;

/**
 * What admins deleted. What users deleted themselves is not here and cannot be restored.
 */
public interface AdminTrashService {
  ResponseEntity<ResponseDto<ResponseSpecification<TrashItemDto>>> find(TrashTypeEnum type, String keyword,
      Pageable pageable);

  ResponseEntity<ResponseDto<Object>> restore(TrashTypeEnum type, Long id);
}
