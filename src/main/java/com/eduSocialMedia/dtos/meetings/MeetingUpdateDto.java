package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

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
public class MeetingUpdateDto {
  // Null fields are left unchanged
  @Size(max = 255, message = "Title maximum length is 255 characters")
  private String title;

  private String description;
  private LocalDateTime scheduledStartAt;
  private LocalDateTime scheduledEndAt;
  private MeetingAccessTypeEnum accessType;
  private Boolean hostMustJoinFirst;
  private Boolean muteOnEntry;
  private Boolean allowScreenShare;
  private Boolean allowChat;
  private Boolean allowReactions;
  private Boolean allowMicrophone;
  private Boolean allowCamera;
  private Boolean allowGuests;
}
