package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;
import com.eduSocialMedia.repositories.entities.AbuseReportEntity;

import jakarta.persistence.LockModeType;

public interface AbuseReportRepository extends JpaRepository<AbuseReportEntity, Long> {
  /** All reports about the same target. */
  interface QueueRow {
    String getTargetType();

    Long getTargetId();

    long getReportCount();

    String getTopReason();

    LocalDateTime getFirstReportedAt();

    LocalDateTime getLastReportedAt();
  }

  boolean existsByReporterIdAndTargetTypeAndTargetIdAndStatus(Long reporterId, ReportTargetEnum targetType,
      Long targetId, ReportStatusEnum status);

  /**
   * One row per target, the most reported first, then whoever has waited the longest.
   *
   * @param targetType null for any
   * @param ownerId 0 for any, otherwise only what is about this user or one of the user's articles
   */
  @Query(value = """
      select r.target_type as targetType, r.target_id as targetId, count(*) as reportCount,
        mode() within group (order by r.reason) as topReason, min(r.created_at) as firstReportedAt,
        max(r.created_at) as lastReportedAt
      from abuse_reports r
      where r.status = :status and (cast(:targetType as varchar) is null or r.target_type = :targetType)
        and (:ownerId = 0 or (r.target_type = 'USER' and r.target_id = :ownerId
          or r.target_type = 'USER_ARTICLE' and r.target_id in
            (select a.id from user_articles a where a.user_id = :ownerId)
          or r.target_type = 'GROUP_ARTICLE' and r.target_id in
            (select a.id from group_articles a where a.author_id = :ownerId)))
      group by r.target_type, r.target_id
      order by count(*) desc, min(r.created_at) asc, r.target_type asc, r.target_id asc
      """, countQuery = """
      select count(*) from (select distinct r.target_type, r.target_id from abuse_reports r
        where r.status = :status and (cast(:targetType as varchar) is null or r.target_type = :targetType)
        and (:ownerId = 0 or (r.target_type = 'USER' and r.target_id = :ownerId
          or r.target_type = 'USER_ARTICLE' and r.target_id in
            (select a.id from user_articles a where a.user_id = :ownerId)
          or r.target_type = 'GROUP_ARTICLE' and r.target_id in
            (select a.id from group_articles a where a.author_id = :ownerId)))) targets
      """, nativeQuery = true)
  Page<QueueRow> findQueue(@Param("status") String status, @Param("targetType") String targetType,
      @Param("ownerId") long ownerId, Pageable pageable);

  /** How many targets have open reports, i.e. the length of the queue. */
  @Query(value = "select count(*) from (select distinct r.target_type, r.target_id from abuse_reports r"
      + " where r.status = 'OPEN') targets", nativeQuery = true)
  long countOpenTargets();

  /** Open reports about the user or one of the user's articles, also those in groups. */
  @Query("select count(r) from AbuseReportEntity r where r.status = ReportStatusEnum.OPEN"
      + " and (r.targetType = ReportTargetEnum.USER and r.targetId = :userId"
      + " or r.targetType = ReportTargetEnum.USER_ARTICLE and r.targetId in"
      + " (select a.id from UserArticleEntity a where a.user.id = :userId)"
      + " or r.targetType = ReportTargetEnum.GROUP_ARTICLE and r.targetId in"
      + " (select a.id from GroupArticleEntity a where a.author.id = :userId))")
  long countOpenAboutUser(@Param("userId") Long userId);

  /** Reports, whatever became of them, about the user or an article of the user, except about this target. */
  @Query("select count(r) from AbuseReportEntity r where not (r.targetType = :targetType and r.targetId = :targetId)"
      + " and (r.targetType = ReportTargetEnum.USER and r.targetId = :userId"
      + " or r.targetType = ReportTargetEnum.USER_ARTICLE and r.targetId in"
      + " (select a.id from UserArticleEntity a where a.user.id = :userId)"
      + " or r.targetType = ReportTargetEnum.GROUP_ARTICLE and r.targetId in"
      + " (select a.id from GroupArticleEntity a where a.author.id = :userId))")
  long countOthersAboutUser(@Param("userId") Long userId, @Param("targetType") ReportTargetEnum targetType,
      @Param("targetId") Long targetId);

  long countByTargetTypeAndTargetIdAndStatus(ReportTargetEnum targetType, Long targetId, ReportStatusEnum status);

  /** Open ones first, then the newest. */
  @Query("select r from AbuseReportEntity r join fetch r.reporter"
      + " where r.targetType = :targetType and r.targetId = :targetId"
      + " order by case when r.status = ReportStatusEnum.OPEN then 0 else 1 end, r.id desc")
  List<AbuseReportEntity> findAllAbout(@Param("targetType") ReportTargetEnum targetType,
      @Param("targetId") Long targetId, Limit limit);

  /**
   * Locks the open reports until the transaction ends. Of two admins who handle them at the same time, the second waits
   * and then finds none.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from AbuseReportEntity r where r.targetType = :targetType and r.targetId = :targetId"
      + " and r.status = ReportStatusEnum.OPEN order by r.id asc")
  List<AbuseReportEntity> lockOpen(@Param("targetType") ReportTargetEnum targetType, @Param("targetId") Long targetId);
}
