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

  boolean existsByGroupIdAndUserIdAndStatusAndRoleIn(Long groupId, Long userId, GroupMemberStatusEnum status,
      Collection<GroupMemberRoleEnum> roles);

  /**
   * The user's memberships with that status in groups that are not deleted, group fetched in the same query,
   * ordered by group name.
   */
  @Query("select gm from GroupMemberEntity gm join fetch gm.group g"
      + " where gm.user.id = :userId and gm.status = :status and g.isDeleted = false"
      + " order by g.name asc, g.id asc")
  List<GroupMemberEntity> findAllWithGroupByUserIdAndStatus(@Param("userId") Long userId,
      @Param("status") GroupMemberStatusEnum status);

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
