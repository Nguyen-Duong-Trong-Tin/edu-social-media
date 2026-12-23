package com.eduSocialMedia.dtos.reports;

import java.time.LocalDateTime;
import java.util.List;

import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.enums.ReportTargetEnum;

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
public class ReportDetailDto {
  private ReportTargetEnum targetType;
  private Long targetId;
  // Null when the row is gone; a deleted target still has one
  private String targetLabel;
  // Null for a group without an owner, and for a group article written by an admin
  private UserBriefResponseDto owner;
  private boolean targetExists;
  // False when the content is hidden, or the user is locked
  private Boolean isActive;
  private Boolean isOwnerActive;
  // The whole text: the article, the description of the group or the bio of the user
  private String content;
  private String images;
  private String videos;
  // Only for a group article
  private Long groupId;
  private String groupName;
  private LocalDateTime targetCreatedAt;
  private long openCount;
  // Reports about the owner or anything else the owner wrote, handled or not. Null without an owner
  private Long ownerOtherReportCount;
  // Open ones first, then the newest, at most 100
  private List<ReportItemDto> reports;
}
