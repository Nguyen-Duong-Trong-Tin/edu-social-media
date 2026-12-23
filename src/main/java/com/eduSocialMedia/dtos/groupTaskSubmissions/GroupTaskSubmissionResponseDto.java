package com.eduSocialMedia.dtos.groupTaskSubmissions;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.BaseResponseDto;
import com.eduSocialMedia.enums.GroupTaskSubmissionStatusEnum;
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
public class GroupTaskSubmissionResponseDto extends BaseResponseDto {
  private String name;
  private String slug;
  private String description;
  private String images;
  private String videos;
  private String materials;
  private String comment;
  private Boolean isActive;
  private Long groupTaskId;
  private Long userId;
  private String userFullName;
  private GroupTaskSubmissionStatusEnum status;
  private BigDecimal score;
  private LocalDateTime gradedAt;
  private Long gradedById;
}
