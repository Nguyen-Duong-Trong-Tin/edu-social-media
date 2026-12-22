package com.eduSocialMedia.converters;

import java.time.LocalDateTime;
import java.util.List;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.meetings.AdminMeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingCreateDto;
import com.eduSocialMedia.dtos.meetings.MeetingDetailResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingInviteeResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingUpdateDto;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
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

  /**
   * lastSessionAt is null when the meeting was never held.
   */
  public AdminMeetingResponseDto toAdminMeetingResponseDto(MeetingEntity entity,
      MeetingSessionEntity activeSessionOrNull, int sessionCount, LocalDateTime lastSessionAt) {
    AdminMeetingResponseDto responseDto = fill(new AdminMeetingResponseDto(), entity, activeSessionOrNull);
    responseDto.setSessionCount(sessionCount);
    responseDto.setLastSessionAt(lastSessionAt);
    return responseDto;
  }

  /**
   * Needs the users to be loaded (or loadable).
   */
  public List<MeetingInviteeResponseDto> toMeetingInviteeResponseDtos(List<MeetingParticipantEntity> participants) {
    return participants.stream().map(participant -> {
      UserEntity user = participant.getUser();
      return MeetingInviteeResponseDto.builder()
          .userId(user.getId())
          .fullName(user.getFullName())
          .avatar(user.getAvatar())
          .email(user.getEmail())
          .role(participant.getRole())
          .build();
    }).toList();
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
