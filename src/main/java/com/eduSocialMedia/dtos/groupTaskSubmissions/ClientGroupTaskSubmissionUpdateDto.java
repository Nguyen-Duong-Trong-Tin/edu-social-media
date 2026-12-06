package com.eduSocialMedia.dtos.groupTaskSubmissions;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Client version of GroupTaskSubmissionUpdateDto: owners cannot change the owner, the admin-controlled isActive flag,
 * or move the submission to another task (one submission per task, lateness is judged against its task).
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class ClientGroupTaskSubmissionUpdateDto {
  @Size(max = 255, message = "Group task submission name maximum length is 255 characters")
  private String name;

  private String description;

  private String comment;
}
