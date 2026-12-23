package com.eduSocialMedia.dtos.search;

import com.eduSocialMedia.enums.SearchTypeEnum;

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
public class SearchResultDto {
  private SearchTypeEnum type;
  private Long id;
  private String title;
  private String subtitle;
  private String avatar;
}
