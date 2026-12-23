package com.eduSocialMedia.dtos.groups;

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
public class GroupSummaryDto {
  private long memberCount;
  private long pendingMemberCount;
  private long articleCount;
  private long taskCount;
  private long meetingCount;
}
