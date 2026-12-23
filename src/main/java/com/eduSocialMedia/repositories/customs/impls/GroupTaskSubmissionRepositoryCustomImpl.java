package com.eduSocialMedia.repositories.customs.impls;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.eduSocialMedia.dtos.groupTaskSubmissions.GroupTaskSubmissionFindDto;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.customs.GroupTaskSubmissionRepositoryCustom;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskSubmissionEntity;
import com.eduSocialMedia.utils.QueryUtil;
import com.eduSocialMedia.utils.ValidationUtil;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Repository
public class GroupTaskSubmissionRepositoryCustomImpl implements GroupTaskSubmissionRepositoryCustom {
  @Override
  public Specification<GroupTaskSubmissionEntity> hasCriteria(GroupTaskSubmissionFindDto query) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", false);
      QueryUtil.addLikePredicate(root, criteriaBuilder, predicates, "name", query.getName());
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isActive", query.getIsActive());

      if (query.getGroupTaskId() != null) {
        predicates.add(criteriaBuilder.equal(root.get("groupTask").get("id"), query.getGroupTaskId()));
      }

      if (!ValidationUtil.isNullOrEmpty(query.getGroupTaskName())) {
        predicates.add(criteriaBuilder.like(
            criteriaBuilder.lower(root.join("groupTask").get("name")),
            "%" + query.getGroupTaskName().toLowerCase() + "%"));
      }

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
  public Specification<GroupTaskSubmissionEntity> isVisibleTo(Long userId) {
    return (root, criteriaQuery, criteriaBuilder) -> {
      Subquery<Long> gradedGroupIds = criteriaQuery.subquery(Long.class);
      Root<GroupMemberEntity> member = gradedGroupIds.from(GroupMemberEntity.class);
      gradedGroupIds.select(member.get("group").get("id")).where(
          criteriaBuilder.equal(member.get("user").get("id"), userId),
          criteriaBuilder.equal(member.get("status"), GroupMemberStatusEnum.APPROVED),
          member.get("role").in(GroupMemberRoleEnum.OWNER, GroupMemberRoleEnum.TEACHER));

      // Hidden or deleted tasks and groups take their submissions along
      Path<GroupTaskEntity> task = root.get("groupTask");
      Predicate taskIsVisible = criteriaBuilder.and(criteriaBuilder.isTrue(task.get("isActive")),
          criteriaBuilder.isFalse(task.get("isDeleted")), criteriaBuilder.isTrue(task.get("group").get("isActive")),
          criteriaBuilder.isFalse(task.get("group").get("isDeleted")));
      return criteriaBuilder.and(taskIsVisible, criteriaBuilder.or(
          criteriaBuilder.equal(root.get("user").get("id"), userId),
          task.get("group").get("id").in(gradedGroupIds)));
    };
  }
}
