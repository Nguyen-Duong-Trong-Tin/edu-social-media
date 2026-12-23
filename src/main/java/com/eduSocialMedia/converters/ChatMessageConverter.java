package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.chatMessages.ChatMessageResponseDto;
import com.eduSocialMedia.repositories.entities.ChatMessageEntity;

@Component
public class ChatMessageConverter {
  private final ModelMapper modelMapper;

  ChatMessageConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public ChatMessageResponseDto toChatMessageResponseDto(ChatMessageEntity entity) {
    ChatMessageResponseDto responseDto = this.modelMapper.map(entity, ChatMessageResponseDto.class);
    if (entity.getUser() != null) {
      responseDto.setUserId(entity.getUser().getId());
      responseDto.setUserFullName(entity.getUser().getFullName());
    }
    if (entity.getChatRoom() != null) {
      responseDto.setChatRoomId(entity.getChatRoom().getId());
    }
    return responseDto;
  }
}
