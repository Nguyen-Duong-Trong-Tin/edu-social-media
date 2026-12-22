package com.eduSocialMedia.repositories.customs.impls;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.eduSocialMedia.dtos.meetings.AdminMeetingFindDto;
import com.eduSocialMedia.dtos.meetings.MeetingFindDto;
import com.eduSocialMedia.enums.MeetingListScopeEnum;
import com.eduSocialMedia.repositories.customs.MeetingRepositoryCustom;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.utils.QueryUtil;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Repository
public class MeetingRepositoryCustomImpl implements MeetingRepositoryCustom {
  // A meeting nobody has started yet stays "upcoming" this long after its scheduled start
  private static final int UPCOMING_GRACE_MINUTES = 30;

  @Override
  public Specification<MeetingEntity> hasCriteria(MeetingFindDto query, Long viewerId,
      Collection<Long> viewerGroupIds, LocalDateTime now) {
    MeetingListScopeEnum scope = query.getScope() == null ? MeetingListScopeEnum.ALL : query.getScope();

    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", false);
      predicates.add(isVisible(root, criteriaQuery, criteriaBuilder, viewerId, viewerGroupIds));

      if (query.getGroupId() != null) {
        predicates.add(criteriaBuilder.equal(root.get("group").get("id"), query.getGroupId()));
      }
      addKeyword(root, criteriaBuilder, predicates, query.getKeyword());

      switch (scope) {
        case UPCOMING -> {
          predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("scheduledStartAt"),
              now.minusMinutes(UPCOMING_GRACE_MINUTES)));
          predicates.add(criteriaBuilder.not(hasSession(root, criteriaQuery, criteriaBuilder, true)));
        }
        case LIVE -> predicates.add(hasSession(root, criteriaQuery, criteriaBuilder, true));
        case PAST -> predicates.add(hasSession(root, criteriaQuery, criteriaBuilder, false));
        case ALL -> {
        }
      }

      criteriaQuery.orderBy(orderOf(scope, root, criteriaQuery, criteriaBuilder));
      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }

  @Override
  public Specification<MeetingEntity> hasAdminCriteria(AdminMeetingFindDto query) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", false);
      addKeyword(root, criteriaBuilder, predicates, query.getKeyword());
      if (query.getGroupId() != null) {
        predicates.add(criteriaBuilder.equal(root.get("group").get("id"), query.getGroupId()));
      }
      if (query.getHostName() != null && !query.getHostName().isBlank()) {
        predicates.add(criteriaBuilder.like(criteriaBuilder.lower(root.get("host").get("fullName")),
            containing(query.getHostName()), QueryUtil.LIKE_ESCAPE));
      }
      if (query.getLive() != null) {
        Predicate live = hasSession(root, criteriaQuery, criteriaBuilder, true);
        predicates.add(query.getLive() ? live : criteriaBuilder.not(live));
      }
      QueryUtil.addDaysPredicate(root, criteriaBuilder, predicates, "createdAt", query.getFrom(), query.getTo());

      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }

  private void addKeyword(Root<MeetingEntity> root, CriteriaBuilder cb, List<Predicate> predicates, String keyword) {
    if (keyword != null && !keyword.isBlank()) {
      predicates.add(cb.or(
          cb.like(cb.lower(root.get("title")), containing(keyword), QueryUtil.LIKE_ESCAPE),
          cb.like(root.get("code"), containing(keyword), QueryUtil.LIKE_ESCAPE)));
    }
  }

  private static String containing(String text) {
    return "%" + QueryUtil.escapeLike(text.trim().toLowerCase()) + "%";
  }

  private Predicate isVisible(Root<MeetingEntity> root, CriteriaQuery<?> criteriaQuery, CriteriaBuilder cb,
      Long viewerId, Collection<Long> viewerGroupIds) {
    Subquery<Integer> participation = criteriaQuery.subquery(Integer.class);
    Root<MeetingParticipantEntity> participant = participation.from(MeetingParticipantEntity.class);
    participation.select(cb.literal(1)).where(
        cb.equal(participant.get("meeting").get("id"), root.get("id")),
        cb.equal(participant.get("user").get("id"), viewerId));

    List<Predicate> reasons = new ArrayList<>();
    reasons.add(cb.equal(root.get("host").get("id"), viewerId));
    reasons.add(cb.exists(participation));
    if (!viewerGroupIds.isEmpty()) {
      reasons.add(root.get("group").get("id").in(viewerGroupIds));
    }
    return cb.or(reasons.toArray(new Predicate[0]));
  }

  private Predicate hasSession(Root<MeetingEntity> root, CriteriaQuery<?> criteriaQuery, CriteriaBuilder cb,
      boolean running) {
    Subquery<Integer> subquery = criteriaQuery.subquery(Integer.class);
    Root<MeetingSessionEntity> session = subquery.from(MeetingSessionEntity.class);
    subquery.select(cb.literal(1)).where(
        cb.equal(session.get("meeting").get("id"), root.get("id")),
        running ? cb.isNull(session.get("endedAt")) : cb.isNotNull(session.get("endedAt")));
    return cb.exists(subquery);
  }

  private List<Order> orderOf(MeetingListScopeEnum scope, Root<MeetingEntity> root, CriteriaQuery<?> criteriaQuery,
      CriteriaBuilder cb) {
    Order newestFirst = cb.desc(root.get("id"));
    return switch (scope) {
      case UPCOMING -> List.of(cb.asc(root.get("scheduledStartAt")), newestFirst);
      case PAST -> {
        Subquery<LocalDateTime> lastEnd = criteriaQuery.subquery(LocalDateTime.class);
        Root<MeetingSessionEntity> session = lastEnd.from(MeetingSessionEntity.class);
        lastEnd.select(cb.greatest(session.<LocalDateTime>get("endedAt")))
            .where(cb.equal(session.get("meeting").get("id"), root.get("id")));
        yield List.of(cb.desc(lastEnd), newestFirst);
      }
      case ALL, LIVE -> List.of(newestFirst);
    };
  }
}
