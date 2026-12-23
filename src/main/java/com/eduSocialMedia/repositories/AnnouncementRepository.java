package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.entities.AnnouncementEntity;

public interface AnnouncementRepository
    extends JpaRepository<AnnouncementEntity, Long>, JpaSpecificationExecutor<AnnouncementEntity> {
  /**
   * Warnings first, then the newest.
   */
  @Query("""
      SELECT a FROM AnnouncementEntity a
      WHERE a.isActive = true AND a.startsAt <= :now AND (a.endsAt IS NULL OR a.endsAt > :now)
      ORDER BY CASE WHEN a.level = com.eduSocialMedia.enums.AnnouncementLevelEnum.WARNING THEN 0 ELSE 1 END,
        a.startsAt DESC, a.id DESC
      """)
  List<AnnouncementEntity> findShownAt(@Param("now") LocalDateTime now, Limit limit);
}
