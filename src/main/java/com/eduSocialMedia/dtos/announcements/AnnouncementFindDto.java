package com.eduSocialMedia.dtos.announcements;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AnnouncementFindDto {
  // In the title or the content
  private String keyword;
}
