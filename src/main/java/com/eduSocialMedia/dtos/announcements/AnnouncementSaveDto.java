package com.eduSocialMedia.dtos.announcements;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.AnnouncementLevelEnum;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * All of an announcement, for an update too: without endsAt it has no end.
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AnnouncementSaveDto {
  @NotBlank(message = "Title is not blank")
  @Size(max = 150, message = "Title maximum length is 150 characters")
  private String title;

  @NotBlank(message = "Content is not blank")
  @Size(max = 1000, message = "Content maximum length is 1000 characters")
  private String content;

  @NotNull(message = "Level is not null")
  private AnnouncementLevelEnum level;

  @NotNull(message = "Start time is not null")
  private LocalDateTime startsAt;

  private LocalDateTime endsAt;

  @NotNull(message = "Status is not null")
  @Builder.Default
  private Boolean isActive = true;
}
