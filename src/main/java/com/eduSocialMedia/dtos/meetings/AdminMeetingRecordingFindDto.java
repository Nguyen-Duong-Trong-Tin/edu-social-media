package com.eduSocialMedia.dtos.meetings;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import com.eduSocialMedia.enums.MeetingRecordingStatusEnum;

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
public class AdminMeetingRecordingFindDto {
  private String meetingCode;
  private MeetingRecordingStatusEnum status;

  // Days the recording was made, both included
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate from;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate to;
}
