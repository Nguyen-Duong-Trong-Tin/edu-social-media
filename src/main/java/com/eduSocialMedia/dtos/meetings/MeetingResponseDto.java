package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDateTime;

import com.eduSocialMedia.dtos.BaseResponseDto;
import com.eduSocialMedia.enums.MeetingAccessTypeEnum;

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
public class MeetingResponseDto extends BaseResponseDto {
  private String code;
  private String joinUrl;
  private String title;
  private String description;

  // Null for personal meetings
  private Long groupId;
  private String groupName;
  private String groupSlug;

  private Long hostId;
  private String hostName;
  private String hostAvatar;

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

  private Boolean live;
  private Long activeSessionId;
  private LocalDateTime liveStartedAt;
}
