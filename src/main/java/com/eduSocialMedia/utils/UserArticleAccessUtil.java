package com.eduSocialMedia.utils;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.UserArticleStatusEnum;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Who may see a personal article. The same rule as a query: UserArticleRepositoryCustom.isVisibleTo.
 */
@Component
public class UserArticleAccessUtil {
  private final FriendshipUtil friendshipUtil;

  public UserArticleAccessUtil(FriendshipUtil friendshipUtil) {
    this.friendshipUtil = friendshipUtil;
  }

  public boolean isVisibleTo(UserArticleEntity article, UserEntity me) {
    Long ownerId = article.getUser().getId();
    if (ownerId.equals(me.getId())) {
      return true;
    }
    if (!Boolean.TRUE.equals(article.getIsActive())) {
      return false;
    }
    boolean isShared = article.getStatus() == UserArticleStatusEnum.PUBLIC
        || article.getStatus() == UserArticleStatusEnum.FRIENDS
            && this.friendshipUtil.areFriends(me.getId(), ownerId);
    return isShared && !this.friendshipUtil.isBlockedEitherWay(me.getId(), ownerId);
  }
}
