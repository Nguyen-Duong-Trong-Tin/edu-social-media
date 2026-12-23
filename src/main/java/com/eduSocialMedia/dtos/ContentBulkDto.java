package com.eduSocialMedia.dtos;

import java.util.List;

import com.eduSocialMedia.enums.ContentBulkActionEnum;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
public class ContentBulkDto {
  @NotEmpty(message = "Ids cannot be empty")
  @Size(max = 100, message = "At most 100 ids")
  private List<@NotNull(message = "Id cannot be null") Long> ids;

  @NotNull(message = "Action is required")
  private ContentBulkActionEnum action;
}
