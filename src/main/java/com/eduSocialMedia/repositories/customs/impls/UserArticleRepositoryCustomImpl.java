package com.eduSocialMedia.repositories.customs.impls;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.eduSocialMedia.dtos.userArticles.UserArticleFindDto;
import com.eduSocialMedia.enums.UserArticleStatusEnum;
import com.eduSocialMedia.repositories.customs.UserArticleRepositoryCustom;
import com.eduSocialMedia.repositories.entities.FriendshipEntity;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserBlockEntity;
import com.eduSocialMedia.utils.QueryUtil;
import com.eduSocialMedia.utils.ValidationUtil;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Repository
public class UserArticleRepositoryCustomImpl implements UserArticleRepositoryCustom {
  @Override
  public Specification<UserArticleEntity> hasCriteria(UserArticleFindDto query) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", false);
      QueryUtil.addLikePredicate(root, criteriaBuilder, predicates, "content", query.getContent());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "status", query.getStatus());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isActive", query.getIsActive());

      if (query.getUserId() != null) {
        predicates.add(criteriaBuilder.equal(root.get("user").get("id"), query.getUserId()));
      }

      if (!ValidationUtil.isNullOrEmpty(query.getUserName())) {
        predicates.add(criteriaBuilder.like(
            criteriaBuilder.lower(root.join("user").get("fullName")),
            "%" + query.getUserName().toLowerCase() + "%"));
      }

      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }

  @Override
  public Specification<UserArticleEntity> isVisibleTo(Long userId) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      Path<Long> ownerId = root.get("user").get("id");

      Subquery<Long> friendship = criteriaQuery.subquery(Long.class);
      Root<FriendshipEntity> friend = friendship.from(FriendshipEntity.class);
      friendship.select(friend.get("id")).where(criteriaBuilder.equal(friend.get("user").get("id"), userId),
          criteriaBuilder.equal(friend.get("friend").get("id"), ownerId));

      Subquery<Long> anyBlock = criteriaQuery.subquery(Long.class);
      Root<UserBlockEntity> block = anyBlock.from(UserBlockEntity.class);
      Path<Long> blockerId = block.get("blocker").get("id");
      Path<Long> blockedId = block.get("blocked").get("id");
      anyBlock.select(block.get("id")).where(criteriaBuilder.or(
          criteriaBuilder.and(criteriaBuilder.equal(blockerId, userId), criteriaBuilder.equal(blockedId, ownerId)),
          criteriaBuilder.and(criteriaBuilder.equal(blockerId, ownerId), criteriaBuilder.equal(blockedId, userId))));

      return criteriaBuilder.or(
          criteriaBuilder.equal(ownerId, userId),
          criteriaBuilder.and(
              criteriaBuilder.isTrue(root.get("isActive")),
              criteriaBuilder.or(
                  criteriaBuilder.equal(root.get("status"), UserArticleStatusEnum.PUBLIC),
                  criteriaBuilder.and(criteriaBuilder.equal(root.get("status"), UserArticleStatusEnum.FRIENDS),
                      criteriaBuilder.exists(friendship))),
              criteriaBuilder.not(criteriaBuilder.exists(anyBlock))));
    };
  }
}
