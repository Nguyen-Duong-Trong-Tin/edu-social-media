package com.eduSocialMedia.repositories;

import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.PermissionRepositoryCustom;
import com.eduSocialMedia.repositories.entities.PermissionEntity;

public interface PermissionRepository
    extends JpaRepository<PermissionEntity, Long>, JpaSpecificationExecutor<PermissionEntity>, PermissionRepositoryCustom {
  Optional<PermissionEntity> findByName(String name);

  Optional<PermissionEntity> findByCode(String code);

  @Query("select p.code from AccountEntity a join a.role r join r.permissions p"
      + " where a.userName = :userName and a.isDeleted = false and a.isActive = true")
  Set<String> findCodesByAccountUserName(@Param("userName") String userName);

  @Query("select p.code from RoleEntity r join r.permissions p where r.id = :roleId")
  Set<String> findCodesByRoleId(@Param("roleId") Long roleId);
}
