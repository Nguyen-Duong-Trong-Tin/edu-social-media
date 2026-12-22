package com.eduSocialMedia.repositories.customs.impls;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.eduSocialMedia.dtos.meetings.AdminMeetingRecordingFindDto;
import com.eduSocialMedia.repositories.customs.MeetingRecordingRepositoryCustom;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;
import com.eduSocialMedia.utils.QueryUtil;

import jakarta.persistence.criteria.Predicate;

@Repository
public class MeetingRecordingRepositoryCustomImpl implements MeetingRecordingRepositoryCustom {
  @Override
  public Specification<MeetingRecordingEntity> hasCriteria(AdminMeetingRecordingFindDto query) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", false);
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "status", query.getStatus());
      if (query.getMeetingCode() != null && !query.getMeetingCode().isBlank()) {
        predicates.add(criteriaBuilder.like(root.get("meeting").get("code"),
            "%" + QueryUtil.escapeLike(query.getMeetingCode().trim().toLowerCase()) + "%", QueryUtil.LIKE_ESCAPE));
      }
      QueryUtil.addDaysPredicate(root, criteriaBuilder, predicates, "createdAt", query.getFrom(), query.getTo());

      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }
}
