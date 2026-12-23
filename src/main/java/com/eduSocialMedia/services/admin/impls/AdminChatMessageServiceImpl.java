package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.ChatMessageConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.chatMessages.ChatMessageFindDto;
import com.eduSocialMedia.dtos.chatMessages.ChatMessageResponseDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.ChatRoomTypeEnum;
import com.eduSocialMedia.repositories.ChatMessageRepository;
import com.eduSocialMedia.repositories.entities.ChatMessageEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminChatMessageService;

/**
 * Messages between friends are private: admins only see those of group rooms.
 */
@Service("adminChatMessageServiceImpl")
public class AdminChatMessageServiceImpl implements AdminChatMessageService {
  private final ChatMessageConverter chatMessageConverter;
  private final ChatMessageRepository chatMessageRepository;
  private final AuditLogService auditLogService;

  AdminChatMessageServiceImpl(ChatMessageConverter chatMessageConverter,
      ChatMessageRepository chatMessageRepository, AuditLogService auditLogService) {
    this.chatMessageConverter = chatMessageConverter;
    this.chatMessageRepository = chatMessageRepository;
    this.auditLogService = auditLogService;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    ChatMessageEntity entity = this.chatMessageRepository
        .findByIdAndIsDeletedFalseAndChatRoomType(id, ChatRoomTypeEnum.GROUP).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Chat message not found");
    }

    entity.setIsDeleted(true);
    this.chatMessageRepository.save(entity);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.CHAT_MESSAGE, entity.getId(),
        entity.getContent(), null);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<ChatMessageResponseDto>>> find(ChatMessageFindDto query,
      Pageable pageable) {
    Specification<ChatMessageEntity> spec = this.chatMessageRepository.hasCriteria(query)
        .and(this.chatMessageRepository.isInGroupRoom());
    Page<ChatMessageEntity> pageResult = this.chatMessageRepository.findAll(spec, pageable);

    List<ChatMessageEntity> items = pageResult.getContent();

    List<ChatMessageResponseDto> responseDtos = items.stream()
        .map(item -> this.chatMessageConverter.toChatMessageResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(pageResult, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ChatMessageResponseDto>> findById(Long id) {
    ChatMessageEntity entity = this.chatMessageRepository
        .findByIdAndIsDeletedFalseAndChatRoomType(id, ChatRoomTypeEnum.GROUP).orElse(null);
    if (entity == null) {
      return ResponseDto.notFound("Chat message not found");
    }

    ChatMessageResponseDto responseDto = this.chatMessageConverter.toChatMessageResponseDto(entity);
    return ResponseDto.success(responseDto);
  }
}
