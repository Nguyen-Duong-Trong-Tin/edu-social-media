package com.eduSocialMedia.utils;

import java.util.List;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.GroupMemberRepository;

/**
 * Role checks for approved group members.
 */
@Component
public class GroupMembershipUtil {
  private static final List<GroupMemberRoleEnum> ALL_ROLES = List.of(GroupMemberRoleEnum.values());
  // Roles that may create tasks, grade submissions and host the group's meetings
  private static final List<GroupMemberRoleEnum> MANAGER_ROLES = List.of(GroupMemberRoleEnum.OWNER,
      GroupMemberRoleEnum.TEACHER);

  private final GroupMemberRepository groupMemberRepository;

  public GroupMembershipUtil(GroupMemberRepository groupMemberRepository) {
    this.groupMemberRepository = groupMemberRepository;
  }

  public boolean isMember(Long groupId, Long userId) {
    return hasRole(groupId, userId, ALL_ROLES);
  }

  public boolean isOwner(Long groupId, Long userId) {
    return hasRole(groupId, userId, List.of(GroupMemberRoleEnum.OWNER));
  }

  public boolean canManageTasks(Long groupId, Long userId) {
    return isManager(groupId, userId);
  }

  public boolean isManager(Long groupId, Long userId) {
    return hasRole(groupId, userId, MANAGER_ROLES);
  }

  /** Ids of the groups the user is an approved member of. */
  public List<Long> findGroupIds(Long userId) {
    return this.groupMemberRepository.findGroupIdsByUserIdAndStatus(userId, GroupMemberStatusEnum.APPROVED);
  }

  public List<Long> findMemberIds(Long groupId) {
    return findUserIds(groupId, ALL_ROLES);
  }

  public List<Long> findManagerIds(Long groupId) {
    return findUserIds(groupId, MANAGER_ROLES);
  }

  private List<Long> findUserIds(Long groupId, List<GroupMemberRoleEnum> roles) {
    return this.groupMemberRepository.findUserIdsByGroupIdAndStatusAndRoleIn(groupId,
        GroupMemberStatusEnum.APPROVED, roles);
  }

  private boolean hasRole(Long groupId, Long userId, List<GroupMemberRoleEnum> roles) {
    return this.groupMemberRepository.existsByGroupIdAndUserIdAndStatusAndRoleIn(groupId, userId,
        GroupMemberStatusEnum.APPROVED, roles);
  }
}
