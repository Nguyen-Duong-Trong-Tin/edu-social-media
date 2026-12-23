package com.eduSocialMedia.dtos.announcements;

import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.BaseResponseDto;
import com.eduSocialMedia.enums.AnnouncementLevelEnum;
import com.eduSocialMedia.enums.AnnouncementStatusEnum;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AnnouncementResponseDto extends BaseResponseDto {
  private String title;
  private String content;
  private AnnouncementLevelEnum level;
  private LocalDateTime startsAt;
  private LocalDateTime endsAt;
  private Boolean isActive;
  private AnnouncementStatusEnum status;
}
