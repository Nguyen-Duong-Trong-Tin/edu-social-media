package com.eduSocialMedia.dtos.users;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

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
public class UserFindDto {
  private String fullName;
  private String email;
  private Boolean isActive;

  // Part of the name or of the email
  private String keyword;

  // Days, both included
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate createdFrom;

  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate createdTo;
}
