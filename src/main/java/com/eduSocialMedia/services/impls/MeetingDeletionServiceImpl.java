package com.eduSocialMedia.services.impls;

import org.springframework.stereotype.Service;

import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.services.MeetingDeletionService;
import com.eduSocialMedia.services.MeetingNotificationService;
import com.eduSocialMedia.services.MeetingSessionLifecycleService;

@Service
public class MeetingDeletionServiceImpl implements MeetingDeletionService {
  private final MeetingRepository meetingRepository;
  private final MeetingSessionLifecycleService meetingSessionLifecycleService;
  private final MeetingNotificationService meetingNotificationService;

  public MeetingDeletionServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionLifecycleService meetingSessionLifecycleService,
      MeetingNotificationService meetingNotificationService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionLifecycleService = meetingSessionLifecycleService;
    this.meetingNotificationService = meetingNotificationService;
  }

  @Override
  public void delete(MeetingEntity meeting) {
    this.meetingSessionLifecycleService.endActiveSession(meeting);
    meeting.setIsDeleted(true);
    meeting.setIcsSequence(meeting.getIcsSequence() + 1);
    this.meetingRepository.save(meeting);
    this.meetingNotificationService.sendCancellation(meeting);
  }
}
