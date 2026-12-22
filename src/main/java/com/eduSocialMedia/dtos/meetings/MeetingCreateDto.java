package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;
import java.util.List;

import com.eduSocialMedia.enums.MeetingAccessTypeEnum;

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
public class MeetingCreateDto {
  @Size(max = 255, message = "Title maximum length is 255 characters")
  private String title;

  private String description;
  private Long groupId;
  private LocalDateTime scheduledStartAt;
  private LocalDateTime scheduledEndAt;
  private MeetingAccessTypeEnum accessType;
  private Boolean hostMustJoinFirst;
  private Boolean muteOnEntry;
  private List<Long> inviteeIds;
}
