package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.announcements.ActiveAnnouncementDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementResponseDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementSaveDto;
import com.eduSocialMedia.repositories.entities.AnnouncementEntity;
import com.eduSocialMedia.utils.MeetingTimeUtil;

@Component
public class AnnouncementConverter {
  private final ModelMapper modelMapper;
  private final MeetingTimeUtil meetingTimeUtil;

  AnnouncementConverter(ModelMapper modelMapper, MeetingTimeUtil meetingTimeUtil) {
    this.modelMapper = modelMapper;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  // Not by ModelMapper, which skips null: a missing end removes the old one
  public AnnouncementEntity copyToAnnouncementEntity(AnnouncementSaveDto dto, AnnouncementEntity entity) {
    entity.setTitle(dto.getTitle());
    entity.setContent(dto.getContent());
    entity.setLevel(dto.getLevel());
    entity.setStartsAt(dto.getStartsAt());
    entity.setEndsAt(dto.getEndsAt());
    entity.setIsActive(dto.getIsActive());
    return entity;
  }

  public AnnouncementResponseDto toAnnouncementResponseDto(AnnouncementEntity entity) {
    AnnouncementResponseDto responseDto = this.modelMapper.map(entity, AnnouncementResponseDto.class);
    responseDto.setStatus(entity.statusAt(this.meetingTimeUtil.now()));
    return responseDto;
  }

  public ActiveAnnouncementDto toActiveAnnouncementDto(AnnouncementEntity entity) {
    return new ActiveAnnouncementDto(entity.getId(), entity.getTitle(), entity.getContent(), entity.getLevel());
  }
}
