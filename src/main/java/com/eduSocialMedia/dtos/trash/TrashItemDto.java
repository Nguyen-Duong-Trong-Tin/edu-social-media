package com.eduSocialMedia.dtos.trash;

import java.time.LocalDateTime;

import com.eduSocialMedia.enums.TrashTypeEnum;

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
public class TrashItemDto {
  private TrashTypeEnum type;
  private Long id;
  private String label;
  private LocalDateTime deletedAt;
  private String deletedByName;
}
