package com.eduSocialMedia.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.repositories.entities.FriendSuggestionDismissalEntity;

public interface FriendSuggestionDismissalRepository extends JpaRepository<FriendSuggestionDismissalEntity, Long> {
  boolean existsByUserIdAndDismissedUserId(Long userId, Long dismissedUserId);
}
