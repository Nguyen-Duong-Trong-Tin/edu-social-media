package com.eduSocialMedia.repositories.customs;

import java.time.LocalDateTime;
import java.util.Collection;

import org.springframework.data.jpa.domain.Specification;

import com.eduSocialMedia.dtos.meetings.AdminMeetingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingFindDto;
import com.eduSocialMedia.repositories.entities.MeetingEntity;

public interface MeetingRepositoryCustom {
  /**
   * Meetings the viewer can see: they host it, have a role in it, or it belongs to one of viewerGroupIds.
   * The scope also decides the order, so use it with an unsorted Pageable.
   */
  Specification<MeetingEntity> hasCriteria(MeetingFindDto query, Long viewerId, Collection<Long> viewerGroupIds,
      LocalDateTime now);

  /**
   * Every meeting that is not deleted, whoever it belongs to.
   */
  Specification<MeetingEntity> hasAdminCriteria(AdminMeetingFindDto query);
}
