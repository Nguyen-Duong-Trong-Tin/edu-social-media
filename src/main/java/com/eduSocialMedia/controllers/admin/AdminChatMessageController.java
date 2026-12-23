package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.chatMessages.ChatMessageFindDto;
import com.eduSocialMedia.dtos.chatMessages.ChatMessageResponseDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminChatMessageService;

@RestController
@RequestMapping("/v1/admin/chat-messages")
public class AdminChatMessageController {
  private final AdminChatMessageService chatMessageService;

  AdminChatMessageController(AdminChatMessageService chatMessageService) {
    this.chatMessageService = chatMessageService;
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_CHATS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.chatMessageService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_CHATS)
  public ResponseEntity<ResponseDto<ResponseSpecification<ChatMessageResponseDto>>> find(ChatMessageFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.chatMessageService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_CHATS)
  public ResponseEntity<ResponseDto<ChatMessageResponseDto>> findById(@PathVariable Long id) {
    return this.chatMessageService.findById(id);
  }
}
