package com.eduSocialMedia.dtos.users;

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
public class UserSummaryDto {
  private long friendCount;
  private long groupCount;
  private long articleCount;
  private long submissionCount;
  private long hostedMeetingCount;
  private long openReportCount;
}
