package com.eduSocialMedia.enums;

/**
 * What another user is to me. BLOCKED means that I blocked them: when they blocked me, the APIs answer 404 instead.
 */
public enum RelationshipStatusEnum {
  SELF,
  NONE,
  REQUEST_SENT,
  REQUEST_RECEIVED,
  FRIENDS,
  BLOCKED
}
