package com.eduSocialMedia.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;
import com.eduSocialMedia.repositories.customs.MeetingRecordingRepositoryCustom;
import com.eduSocialMedia.repositories.entities.MeetingRecordingEntity;

import jakarta.persistence.LockModeType;

public interface MeetingRecordingRepository extends JpaRepository<MeetingRecordingEntity, Long>,
    JpaSpecificationExecutor<MeetingRecordingEntity>, MeetingRecordingRepositoryCustom {
  @Override
  @EntityGraph(attributePaths = { "meeting", "session", "startedBy" })
  Page<MeetingRecordingEntity> findAll(Specification<MeetingRecordingEntity> spec, Pageable pageable);

  /**
   * The recording people in the room must know about. One that a host has stopped no longer counts, although its
   * file is still being finished.
   */
  @Query("select r from MeetingRecordingEntity r left join fetch r.startedBy where r.session.id = :sessionId"
      + " and r.status in (STARTING, RECORDING) and r.endedAt is null")
  Optional<MeetingRecordingEntity> findRunning(@Param("sessionId") Long sessionId);

  /**
   * Recordings LiveKit has not finished yet.
   */
  @Query("select r from MeetingRecordingEntity r where r.status in (STARTING, RECORDING)")
  List<MeetingRecordingEntity> findAllUnfinished();

  List<MeetingRecordingEntity> findAllBySessionIdAndIsDeletedFalse(Long sessionId);

  Optional<MeetingRecordingEntity> findFirstBySessionIdAndStatusIn(Long sessionId,
      Collection<MeetingRecordingStatusEnum> statuses);

  /**
   * Locks the row until the transaction ends: LiveKit may report on the same recording twice at the same time.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from MeetingRecordingEntity r where r.egressId = :egressId or r.audioEgressId = :egressId")
  Optional<MeetingRecordingEntity> lockByEgressId(@Param("egressId") String egressId);

  @EntityGraph(attributePaths = { "meeting", "meeting.host", "meeting.group", "session", "startedBy" })
  Optional<MeetingRecordingEntity> findByIdAndIsDeletedFalse(Long id);

  @EntityGraph(attributePaths = { "meeting", "session", "startedBy" })
  List<MeetingRecordingEntity> findAllByMeetingIdAndIsDeletedFalseOrderByCreatedAtDescIdDesc(Long meetingId);

  List<MeetingRecordingEntity> findAllByIsDeletedFalseAndStatusInAndCreatedAtBefore(
      Collection<MeetingRecordingStatusEnum> statuses, LocalDateTime createdAt);

  /**
   * Only touches this column: LiveKit's report on the recording may be saved at the same moment.
   */
  @Transactional
  @Modifying
  @Query("update MeetingRecordingEntity r set r.endedAt = :endedAt where r.id = :id and r.endedAt is null")
  void markStopped(@Param("id") Long id, @Param("endedAt") LocalDateTime endedAt);

  /**
   * Adds the sound file to a recording that is still running. Returns 0 when it was stopped in the meantime.
   */
  @Transactional
  @Modifying
  @Query("update MeetingRecordingEntity r set r.audioEgressId = :egressId, r.audioStorageKey = :storageKey"
      + " where r.id = :id and r.status in (STARTING, RECORDING) and r.endedAt is null")
  int addAudio(@Param("id") Long id, @Param("egressId") String egressId, @Param("storageKey") String storageKey);

  @Transactional
  @Modifying
  @Query("update MeetingRecordingEntity r set r.isDeleted = true, r.updatedAt = current_timestamp where r.id = :id")
  void markDeleted(@Param("id") Long id);

  /**
   * Recordings of each session that are ready or on their way. Sessions without any are missing from the result.
   */
  @Query("select r.session.id as sessionId, count(r) as recordingCount from MeetingRecordingEntity r"
      + " where r.session.id in :sessionIds and r.isDeleted = false and r.status <> FAILED group by r.session.id")
  List<SessionRecordingCount> countRecordings(@Param("sessionIds") Collection<Long> sessionIds);

  @Query("select count(r) as recordingCount, coalesce(sum(r.sizeBytes), 0) as totalBytes"
      + " from MeetingRecordingEntity r where r.status = READY and r.isDeleted = false")
  RecordingTotals sumReady();

  interface RecordingTotals {
    Long getRecordingCount();

    Long getTotalBytes();
  }

  interface SessionRecordingCount {
    Long getSessionId();

    Integer getRecordingCount();
  }
}
