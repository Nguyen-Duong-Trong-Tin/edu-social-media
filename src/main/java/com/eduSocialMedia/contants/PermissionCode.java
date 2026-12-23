package com.eduSocialMedia.contants;

/**
 * Permission codes checked by @Auth(permissions = ...). They must exist in the permissions table
 * (seeded by sql.txt and Flyway migrations).
 */
public final class PermissionCode {
  public static final String VIEW_USERS = "PERM_VIEW_USERS";
  public static final String CREATE_USERS = "PERM_CREATE_USERS";
  public static final String EDIT_USERS = "PERM_EDIT_USERS";
  public static final String DELETE_USERS = "PERM_DELETE_USERS";

  public static final String VIEW_ROLES = "PERM_VIEW_ROLES";
  public static final String CREATE_ROLES = "PERM_CREATE_ROLES";
  public static final String EDIT_ROLES = "PERM_EDIT_ROLES";
  public static final String DELETE_ROLES = "PERM_DELETE_ROLES";

  public static final String VIEW_PERMISSIONS = "PERM_VIEW_PERMISSIONS";
  public static final String ASSIGN_PERMISSIONS = "PERM_ASSIGN_PERMISSIONS";

  public static final String VIEW_ACCOUNTS = "PERM_VIEW_ACCOUNTS";
  public static final String CREATE_ACCOUNTS = "PERM_CREATE_ACCOUNTS";
  public static final String EDIT_ACCOUNTS = "PERM_EDIT_ACCOUNTS";
  public static final String DELETE_ACCOUNTS = "PERM_DELETE_ACCOUNTS";

  // Group topics, groups, group articles, group tasks and group task submissions
  public static final String VIEW_GROUPS = "PERM_VIEW_GROUPS";
  public static final String CREATE_GROUPS = "PERM_CREATE_GROUPS";
  public static final String EDIT_GROUPS = "PERM_EDIT_GROUPS";
  public static final String DELETE_GROUPS = "PERM_DELETE_GROUPS";

  // Chat rooms and chat messages
  public static final String VIEW_CHATS = "PERM_VIEW_CHATS";
  public static final String CREATE_CHATS = "PERM_CREATE_CHATS";
  public static final String EDIT_CHATS = "PERM_EDIT_CHATS";
  public static final String DELETE_CHATS = "PERM_DELETE_CHATS";

  public static final String VIEW_MEETINGS = "PERM_VIEW_MEETINGS";
  public static final String EDIT_MEETINGS = "PERM_EDIT_MEETINGS";
  public static final String DELETE_MEETINGS = "PERM_DELETE_MEETINGS";
  public static final String VIEW_RECORDINGS = "PERM_VIEW_RECORDINGS";
  public static final String DELETE_RECORDINGS = "PERM_DELETE_RECORDINGS";

  // User articles
  public static final String VIEW_POSTS = "PERM_VIEW_POSTS";
  public static final String CREATE_POST = "PERM_CREATE_POST";
  public static final String EDIT_POST = "PERM_EDIT_POST";
  public static final String DELETE_POST = "PERM_DELETE_POST";

  // Reading sidebar links needs no permission: every admin page renders the sidebar
  public static final String CREATE_SIDEBAR_LINKS = "PERM_CREATE_SIDEBAR_LINKS";
  public static final String EDIT_SIDEBAR_LINKS = "PERM_EDIT_SIDEBAR_LINKS";
  public static final String DELETE_SIDEBAR_LINKS = "PERM_DELETE_SIDEBAR_LINKS";

  public static final String LOCK_USERS = "PERM_LOCK_USERS";
  public static final String VIEW_AUDIT_LOGS = "PERM_VIEW_AUDIT_LOGS";
  public static final String RESTORE_DATA = "PERM_RESTORE_DATA";
  public static final String MANAGE_ANNOUNCEMENTS = "PERM_MANAGE_ANNOUNCEMENTS";
  public static final String EXPORT_DATA = "PERM_EXPORT_DATA";

  // What users report, not to be confused with the statistics of PERM_VIEW_REPORTS
  public static final String VIEW_ABUSE_REPORTS = "PERM_VIEW_ABUSE_REPORTS";
  public static final String HANDLE_ABUSE_REPORTS = "PERM_HANDLE_ABUSE_REPORTS";

  private PermissionCode() {
  }
}
