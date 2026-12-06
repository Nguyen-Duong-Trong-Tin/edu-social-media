package com.eduSocialMedia.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;

public interface GroupMemberRepository extends JpaRepository<GroupMemberEntity, Long> {
  Optional<GroupMemberEntity> findByGroupIdAndUserId(Long groupId, Long userId);

  List<GroupMemberEntity> findAllByGroupIdOrderByIdAsc(Long groupId);

  boolean existsByGroupIdAndUserIdAndStatusAndRoleIn(Long groupId, Long userId, GroupMemberStatusEnum status,
      Collection<GroupMemberRoleEnum> roles);
}
