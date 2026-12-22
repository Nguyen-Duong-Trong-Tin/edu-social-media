package com.eduSocialMedia.repositories.customs;

import org.springframework.data.jpa.domain.Specification;
import com.eduSocialMedia.dtos.userArticles.UserArticleFindDto;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;

public interface UserArticleRepositoryCustom {
  Specification<UserArticleEntity> hasCriteria(UserArticleFindDto query);

  /**
   * Every article owned by userId, plus the PUBLIC ones and the FRIENDS ones of their friends, unless either blocked the
   * other.
   */
  Specification<UserArticleEntity> isVisibleTo(Long userId);
}
