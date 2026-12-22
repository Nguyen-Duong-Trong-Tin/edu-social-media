package com.eduSocialMedia.repositories.customs;

import org.springframework.data.jpa.domain.Specification;

import com.eduSocialMedia.dtos.meetings.AdminMeetingRecordingFindDto;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;

public interface MeetingRecordingRepositoryCustom {
  Specification<MeetingRecordingEntity> hasCriteria(AdminMeetingRecordingFindDto query);
}
