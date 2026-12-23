package com.eduSocialMedia.repositories.customs.impls;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.eduSocialMedia.dtos.auditLogs.AuditLogFindDto;
import com.eduSocialMedia.repositories.customs.AdminAuditLogRepositoryCustom;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.utils.QueryUtil;

import jakarta.persistence.criteria.Predicate;

@Repository
public class AdminAuditLogRepositoryCustomImpl implements AdminAuditLogRepositoryCustom {
  @Override
  public Specification<AdminAuditLogEntity> hasCriteria(AuditLogFindDto query) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "accountId", query.getAccountId());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "action", query.getAction());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "targetType", query.getTargetType());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "targetId", query.getTargetId());
      QueryUtil.addDaysPredicate(root, criteriaBuilder, predicates, "createdAt", query.getFrom(), query.getTo());
      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }
}
