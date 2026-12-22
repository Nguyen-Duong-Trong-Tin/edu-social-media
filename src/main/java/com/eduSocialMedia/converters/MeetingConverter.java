package com.eduSocialMedia.converters;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingUpdateDto;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

@Component
public class MeetingConverter {
  private final ModelMapper modelMapper;
  private final String frontendBaseUrl;

  public MeetingConverter(ModelMapper modelMapper, @Value("${meeting.frontend_base_url}") String frontendBaseUrl) {
    this.modelMapper = modelMapper;
    this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
  }

  /**
   * Copies the plain fields only: the caller sets code, host and group.
   */
  public MeetingEntity toMeetingEntity(MeetingCreateDto createDto) {
    MeetingEntity entity = this.modelMapper.map(createDto, MeetingEntity.class);
    entity.setId(null);
    entity.setGroup(null);
    return entity;
  }

  /**
   * Needs the host and group to be loaded (or loadable). The session is null when nobody is in the meeting.
   */
  public MeetingResponseDto toMeetingResponseDto(MeetingEntity entity, MeetingSessionEntity activeSessionOrNull) {
    return fill(new MeetingResponseDto(), entity, activeSessionOrNull);
  }

  public MeetingDetailResponseDto toMeetingDetailResponseDto(MeetingEntity entity,
      MeetingSessionEntity activeSessionOrNull) {
    return fill(new MeetingDetailResponseDto(), entity, activeSessionOrNull);
  }

  public MeetingEntity copyToMeetingEntity(MeetingUpdateDto updateDto, MeetingEntity entity) {
    this.modelMapper.map(updateDto, entity);
    return entity;
  }

  public String joinUrlOf(MeetingEntity entity) {
    return this.frontendBaseUrl + "/meet/" + entity.getCode();
  }

  private <T extends MeetingResponseDto> T fill(T responseDto, MeetingEntity entity,
      MeetingSessionEntity activeSessionOrNull) {
    this.modelMapper.map(entity, responseDto);
    responseDto.setJoinUrl(joinUrlOf(entity));

    GroupEntity group = entity.getGroup();
    if (group != null) {
      responseDto.setGroupId(group.getId());
      responseDto.setGroupName(group.getName());
      responseDto.setGroupSlug(group.getSlug());
    }

    UserEntity host = entity.getHost();
    responseDto.setHostId(host.getId());
    responseDto.setHostName(host.getFullName());
    responseDto.setHostAvatar(host.getAvatar());

    responseDto.setLive(activeSessionOrNull != null);
    if (activeSessionOrNull != null) {
      responseDto.setActiveSessionId(activeSessionOrNull.getId());
      responseDto.setLiveStartedAt(activeSessionOrNull.getStartedAt());
    }
    return responseDto;
  }
}
