package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.FriendSuggestionDismissalEntity;

public interface FriendSuggestionDismissalRepository extends JpaRepository<FriendSuggestionDismissalEntity, Long> {
  boolean existsByUserIdAndDismissedUserId(Long userId, Long dismissedUserId);

  /**
   * Does nothing when the suggestion is already dismissed, also by a request that runs at the same time.
   */
  @Modifying
  @Query(value = "insert into friend_suggestion_dismissals (user_id, dismissed_user_id, created_at, updated_at)"
      + " values (:userId, :dismissedUserId, :now, :now) on conflict (user_id, dismissed_user_id) do nothing",
      nativeQuery = true)
  int dismiss(@Param("userId") Long userId, @Param("dismissedUserId") Long dismissedUserId,
      @Param("now") LocalDateTime now);
}
