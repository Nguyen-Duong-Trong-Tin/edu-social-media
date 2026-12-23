package com.eduSocialMedia.dtos.announcements;

import com.eduSocialMedia.enums.AnnouncementLevelEnum;

/**
 * What users get to see.
 */
public record ActiveAnnouncementDto(Long id, String title, String content, AnnouncementLevelEnum level) {
}
