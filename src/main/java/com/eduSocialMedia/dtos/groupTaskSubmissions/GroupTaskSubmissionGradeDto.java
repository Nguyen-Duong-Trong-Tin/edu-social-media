package com.eduSocialMedia.dtos.groupTaskSubmissions;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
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
public class GroupTaskSubmissionGradeDto {
  @NotNull(message = "Score is required")
  @DecimalMin(value = "0", message = "Score must be between 0 and 100")
  @DecimalMax(value = "100", message = "Score must be between 0 and 100")
  @Digits(integer = 3, fraction = 2, message = "Score can have at most 2 decimal places")
  private BigDecimal score;
}
