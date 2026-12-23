package com.eduSocialMedia.repositories.customs.impls;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.eduSocialMedia.dtos.groupArticles.GroupArticleFindDto;
import com.eduSocialMedia.repositories.customs.GroupArticleRepositoryCustom;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.utils.QueryUtil;
import com.eduSocialMedia.utils.ValidationUtil;

import jakarta.persistence.criteria.Predicate;

@Repository
public class GroupArticleRepositoryCustomImpl implements GroupArticleRepositoryCustom {
  @Override
  public Specification<GroupArticleEntity> hasCriteria(GroupArticleFindDto query) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", false);
      QueryUtil.addLikePredicate(root, criteriaBuilder, predicates, "name", query.getName());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isActive", query.getIsActive());

      if (query.getAuthorId() != null) {
        predicates.add(criteriaBuilder.equal(root.get("author").get("id"), query.getAuthorId()));
      }
      if (query.getGroupId() != null) {
        predicates.add(criteriaBuilder.equal(root.get("group").get("id"), query.getGroupId()));
      }

      if (!ValidationUtil.isNullOrEmpty(query.getGroupName())) {
        predicates.add(criteriaBuilder.like(
            criteriaBuilder.lower(root.join("group").get("name")),
            "%" + query.getGroupName().toLowerCase() + "%"));
      }

      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }

  @Override
  public Specification<GroupArticleEntity> isVisible() {
    return (root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.and(criteriaBuilder.isTrue(root.get("isActive")),
        criteriaBuilder.isTrue(root.get("group").get("isActive")),
        criteriaBuilder.isFalse(root.get("group").get("isDeleted")));
  }
}
