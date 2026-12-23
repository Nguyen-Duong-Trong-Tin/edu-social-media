package com.eduSocialMedia.dtos.realtime;

/**
 * Published once a user has been logged out everywhere: lock, deletion, new password, logout.
 */
public record TokensRevokedEvent(Long userId) {
}
