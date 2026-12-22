package com.eduSocialMedia.converters;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.meetings.MeetingRecordingResponseDto;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

@Component
public class MeetingRecordingConverter {
  public MeetingRecordingResponseDto toResponseDto(MeetingRecordingEntity recording) {
    MeetingEntity meeting = recording.getMeeting();
    UserEntity startedBy = recording.getStartedBy();
    return MeetingRecordingResponseDto.builder()
        .id(recording.getId())
        .meetingId(meeting.getId())
        .meetingCode(meeting.getCode())
        .meetingTitle(meeting.getTitle())
        .sessionId(recording.getSession().getId())
        .status(recording.getStatus())
        .startedById(startedBy == null ? null : startedBy.getId())
        .startedByName(startedBy == null ? null : startedBy.getFullName())
        .startedAt(recording.getStartedAt())
        .endedAt(recording.getEndedAt())
        .durationSeconds(recording.getDurationSeconds())
        .sizeBytes(recording.getSizeBytes())
        .hasAudio(recording.getAudioStorageKey() != null)
        .createdAt(recording.getCreatedAt())
        .build();
  }
}
