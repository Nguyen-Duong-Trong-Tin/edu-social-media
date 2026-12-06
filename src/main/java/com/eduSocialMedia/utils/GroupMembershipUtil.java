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
  // Roles that may create tasks and grade submissions
  private static final List<GroupMemberRoleEnum> TASK_MANAGER_ROLES = List.of(GroupMemberRoleEnum.OWNER,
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
    return hasRole(groupId, userId, TASK_MANAGER_ROLES);
  }

  private boolean hasRole(Long groupId, Long userId, List<GroupMemberRoleEnum> roles) {
    return this.groupMemberRepository.existsByGroupIdAndUserIdAndStatusAndRoleIn(groupId, userId,
        GroupMemberStatusEnum.APPROVED, roles);
  }
}
