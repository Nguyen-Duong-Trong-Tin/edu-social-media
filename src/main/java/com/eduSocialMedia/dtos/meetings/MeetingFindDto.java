package com.eduSocialMedia.dtos.meetings;

import com.eduSocialMedia.enums.MeetingListScopeEnum;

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
public class MeetingFindDto {
  private Long groupId;
  private MeetingListScopeEnum scope;
  private String keyword;
}
