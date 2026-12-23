package com.eduSocialMedia.enums;

import com.eduSocialMedia.contants.PermissionCode;

/**
 * What the overview counts, each with the table and the permission it takes.
 */
public enum OverviewPartEnum {
  USERS("users", PermissionCode.VIEW_USERS),
  GROUPS("groups", PermissionCode.VIEW_GROUPS),
  USER_ARTICLES("user_articles", PermissionCode.VIEW_POSTS),
  GROUP_ARTICLES("group_articles", PermissionCode.VIEW_GROUPS),
  MEETINGS("meetings", PermissionCode.VIEW_MEETINGS);

  private final String table;
  private final String permission;

  OverviewPartEnum(String table, String permission) {
    this.table = table;
    this.permission = permission;
  }

  public String getTable() {
    return this.table;
  }

  public String getPermission() {
    return this.permission;
  }
}
