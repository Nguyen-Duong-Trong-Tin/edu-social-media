package com.eduSocialMedia.utils;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.repositories.PermissionRepository;

/**
 * Permission codes of accounts, used by AuthInterceptor for @Auth(permissions = ...).
 * Cached per account for one minute; callers evict when role permissions or an account's role change.
 */
@Component
public class PermissionUtil {
  private static final long CACHE_TTL_MS = 60_000;

  private final PermissionRepository permissionRepository;
  private final Map<String, CachedPermissions> cache = new ConcurrentHashMap<>();

  private record CachedPermissions(Set<String> codes, long expiresAt) {
  }

  public PermissionUtil(PermissionRepository permissionRepository) {
    this.permissionRepository = permissionRepository;
  }

  /**
   * Codes of an active account's role (empty for a missing, deleted or inactive account).
   */
  public Set<String> getAccountPermissionCodes(String userName) {
    CachedPermissions cached = this.cache.get(userName);
    if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
      return cached.codes();
    }

    Set<String> codes = Set.copyOf(this.permissionRepository.findCodesByAccountUserName(userName));
    this.cache.put(userName, new CachedPermissions(codes, System.currentTimeMillis() + CACHE_TTL_MS));
    return codes;
  }

  public Set<String> getRolePermissionCodes(Long roleId) {
    return Set.copyOf(this.permissionRepository.findCodesByRoleId(roleId));
  }

  public void evictAccount(String userName) {
    TransactionUtil.runAfterCommit(() -> this.cache.remove(userName));
  }

  // A role's permissions changed: every account using it is affected
  public void evictAll() {
    TransactionUtil.runAfterCommit(this.cache::clear);
  }
}
