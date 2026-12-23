package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;

public interface GroupMemberRepository extends JpaRepository<GroupMemberEntity, Long> {
  Optional<GroupMemberEntity> findByGroupIdAndUserId(Long groupId, Long userId);

  List<GroupMemberEntity> findAllByGroupIdOrderByIdAsc(Long groupId);

  long countByGroupIdAndRoleAndStatus(Long groupId, GroupMemberRoleEnum role, GroupMemberStatusEnum status);

  long countByGroupIdAndStatus(Long groupId, GroupMemberStatusEnum status);

  /**
   * Members that are not deleted, those who wait for approval first, then owners and teachers. A null role or status
   * means any.
   *
   * @param pattern for the name or the email, case-insensitive LIKE escaped with '!'
   */
  @Query(value = "select gm from GroupMemberEntity gm join fetch gm.user u where gm.group.id = :groupId"
      + " and u.isDeleted = false and (:role is null or gm.role = :role) and (:status is null or gm.status = :status)"
      + " and (u.fullName ilike :pattern escape '!' or u.email ilike :pattern escape '!')"
      + " order by case when gm.status = GroupMemberStatusEnum.PENDING then 0 else 1 end,"
      + " case gm.role when GroupMemberRoleEnum.OWNER then 0 when GroupMemberRoleEnum.TEACHER then 1 else 2 end,"
      + " u.fullName asc, gm.id asc",
      countQuery = "select count(gm) from GroupMemberEntity gm join gm.user u where gm.group.id = :groupId"
          + " and u.isDeleted = false and (:role is null or gm.role = :role)"
          + " and (:status is null or gm.status = :status)"
          + " and (u.fullName ilike :pattern escape '!' or u.email ilike :pattern escape '!')")
  Page<GroupMemberEntity> findPage(@Param("groupId") Long groupId, @Param("pattern") String pattern,
      @Param("role") GroupMemberRoleEnum role, @Param("status") GroupMemberStatusEnum status, Pageable pageable);

  boolean existsByGroupIdAndUserIdAndStatusAndRoleIn(Long groupId, Long userId, GroupMemberStatusEnum status,
      Collection<GroupMemberRoleEnum> roles);

  /**
   * The user's memberships with that status in groups that are neither deleted nor hidden, group fetched in the same
   * query, ordered by group name.
   */
  @Query("select gm from GroupMemberEntity gm join fetch gm.group g"
      + " where gm.user.id = :userId and gm.status = :status and g.isDeleted = false and g.isActive = true"
      + " order by g.name asc, g.id asc")
  List<GroupMemberEntity> findAllWithGroupByUserIdAndStatus(@Param("userId") Long userId,
      @Param("status") GroupMemberStatusEnum status);

  /** Everybody who waits to be let into a group, whichever it is. */
  @Query("select count(gm) from GroupMemberEntity gm where gm.status = GroupMemberStatusEnum.PENDING"
      + " and gm.group.isDeleted = false and gm.user.isDeleted = false")
  long countPending();

  /** The owners of all these groups, whoever joined first comes first. */
  @Query("select gm from GroupMemberEntity gm join fetch gm.user where gm.group.id in :groupIds"
      + " and gm.role = GroupMemberRoleEnum.OWNER and gm.status = GroupMemberStatusEnum.APPROVED order by gm.id asc")
  List<GroupMemberEntity> findOwnersWithUser(@Param("groupIds") Collection<Long> groupIds);

  /**
   * Ids of the groups, not deleted, where the user has a membership with that status.
   */
  @Query("select gm.group.id from GroupMemberEntity gm"
      + " where gm.user.id = :userId and gm.status = :status and gm.group.isDeleted = false")
  List<Long> findGroupIdsByUserIdAndStatus(@Param("userId") Long userId,
      @Param("status") GroupMemberStatusEnum status);

  @Query("select count(gm) from GroupMemberEntity gm"
      + " where gm.user.id = :userId and gm.status = :status and gm.group.isDeleted = false")
  long countGroups(@Param("userId") Long userId, @Param("status") GroupMemberStatusEnum status);

  @Query(value = "select gm from GroupMemberEntity gm join fetch gm.group g"
      + " where gm.user.id = :userId and g.isDeleted = false order by g.name asc, g.id asc",
      countQuery = "select count(gm) from GroupMemberEntity gm"
          + " where gm.user.id = :userId and gm.group.isDeleted = false")
  Page<GroupMemberEntity> findPageWithGroupByUserId(@Param("userId") Long userId, Pageable pageable);

  @Query("select gm.user.id from GroupMemberEntity gm"
      + " where gm.group.id = :groupId and gm.status = :status and gm.role in :roles order by gm.id asc")
  List<Long> findUserIdsByGroupIdAndStatusAndRoleIn(@Param("groupId") Long groupId,
      @Param("status") GroupMemberStatusEnum status, @Param("roles") Collection<GroupMemberRoleEnum> roles);
}
