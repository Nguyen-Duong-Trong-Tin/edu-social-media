package com.eduSocialMedia.repositories;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.enums.FriendRequestStatusEnum;
import com.eduSocialMedia.repositories.entities.FriendRequestEntity;

public interface FriendRequestRepository extends JpaRepository<FriendRequestEntity, Long> {
  /**
   * The pending request between two users, whoever sent it. The database allows only one.
   */
  @Query("select r from FriendRequestEntity r where r.status = FriendRequestStatusEnum.PENDING"
      + " and ((r.sender.id = :a and r.receiver.id = :b) or (r.sender.id = :b and r.receiver.id = :a))")
  Optional<FriendRequestEntity> findPendingBetween(@Param("a") Long a, @Param("b") Long b);

  @Query("select r from FriendRequestEntity r where r.status = FriendRequestStatusEnum.PENDING"
      + " and ((r.sender.id = :me and r.receiver.id in :others) or (r.sender.id in :others and r.receiver.id = :me))")
  List<FriendRequestEntity> findPendingWith(@Param("me") Long me, @Param("others") Collection<Long> others);

  Optional<FriendRequestEntity> findFirstBySenderIdAndReceiverIdAndStatusOrderByRespondedAtDesc(Long senderId,
      Long receiverId, FriendRequestStatusEnum status);

  /**
   * Pending requests from active users, newest first.
   */
  @Query(value = "select r from FriendRequestEntity r join fetch r.sender u where r.receiver.id = :userId"
      + " and r.status = FriendRequestStatusEnum.PENDING and u.isActive = true and u.isDeleted = false"
      + " order by r.createdAt desc, r.id desc",
      countQuery = "select count(r) from FriendRequestEntity r join r.sender u where r.receiver.id = :userId"
          + " and r.status = FriendRequestStatusEnum.PENDING and u.isActive = true and u.isDeleted = false")
  Page<FriendRequestEntity> findPendingReceived(@Param("userId") Long userId, Pageable pageable);

  /**
   * Pending requests to active users, newest first.
   */
  @Query(value = "select r from FriendRequestEntity r join fetch r.receiver u where r.sender.id = :userId"
      + " and r.status = FriendRequestStatusEnum.PENDING and u.isActive = true and u.isDeleted = false"
      + " order by r.createdAt desc, r.id desc",
      countQuery = "select count(r) from FriendRequestEntity r join r.receiver u where r.sender.id = :userId"
          + " and r.status = FriendRequestStatusEnum.PENDING and u.isActive = true and u.isDeleted = false")
  Page<FriendRequestEntity> findPendingSent(@Param("userId") Long userId, Pageable pageable);

  /**
   * As many as findPendingReceived lists.
   */
  @Query("select count(r) from FriendRequestEntity r join r.sender u where r.receiver.id = :userId"
      + " and r.status = FriendRequestStatusEnum.PENDING and u.isActive = true and u.isDeleted = false")
  long countPendingReceived(@Param("userId") Long userId);

  /**
   * Closes a pending request. Returns 0 when someone closed it first.
   */
  @Modifying
  @Query("update FriendRequestEntity r set r.status = :status, r.respondedAt = :respondedAt,"
      + " r.updatedAt = current_timestamp where r.id = :id and r.status = FriendRequestStatusEnum.PENDING")
  int close(@Param("id") Long id, @Param("status") FriendRequestStatusEnum status,
      @Param("respondedAt") LocalDateTime respondedAt);

  @Modifying
  @Query("update FriendRequestEntity r set r.status = FriendRequestStatusEnum.CANCELED, r.respondedAt = :respondedAt,"
      + " r.updatedAt = current_timestamp where r.status = FriendRequestStatusEnum.PENDING"
      + " and ((r.sender.id = :a and r.receiver.id = :b) or (r.sender.id = :b and r.receiver.id = :a))")
  int cancelBetween(@Param("a") Long a, @Param("b") Long b, @Param("respondedAt") LocalDateTime respondedAt);

  long countByStatus(FriendRequestStatusEnum status);

  /**
   * Accepted requests by the day they were accepted. Days without any are missing from the result.
   */
  @Query(value = "select cast(responded_at as date) as day, count(*) as accepted from friend_requests"
      + " where status = 'ACCEPTED' and responded_at >= :from group by cast(responded_at as date)",
      nativeQuery = true)
  List<DailyAccepted> countAcceptedByDay(@Param("from") LocalDateTime from);

  interface DailyAccepted {
    LocalDate getDay();

    Long getAccepted();
  }
}
