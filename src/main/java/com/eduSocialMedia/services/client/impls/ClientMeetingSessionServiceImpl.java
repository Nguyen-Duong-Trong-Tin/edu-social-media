package com.eduSocialMedia.services.client.impls;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.MeetingErrorCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.meetings.MeetingAttendanceResponseDto;
import com.eduSocialMedia.dtos.meetings.MeetingSessionResponseDto;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.MeetingAttendanceReportService;
import com.eduSocialMedia.services.client.ClientMeetingSessionService;
import com.eduSocialMedia.utils.GroupMembershipUtil;
import com.eduSocialMedia.utils.MeetingAccessUtil;

@Service
public class ClientMeetingSessionServiceImpl implements ClientMeetingSessionService {
  private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");
  private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "startedAt", "id");

  private final MeetingRepository meetingRepository;
  private final MeetingSessionRepository meetingSessionRepository;
  private final GroupRepository groupRepository;
  private final GroupMembershipUtil groupMembershipUtil;
  private final MeetingAccessUtil meetingAccessUtil;
  private final MeetingAttendanceReportService reportService;

  ClientMeetingSessionServiceImpl(MeetingRepository meetingRepository,
      MeetingSessionRepository meetingSessionRepository, GroupRepository groupRepository,
      GroupMembershipUtil groupMembershipUtil, MeetingAccessUtil meetingAccessUtil,
      MeetingAttendanceReportService reportService) {
    this.meetingRepository = meetingRepository;
    this.meetingSessionRepository = meetingSessionRepository;
    this.groupRepository = groupRepository;
    this.groupMembershipUtil = groupMembershipUtil;
    this.meetingAccessUtil = meetingAccessUtil;
    this.reportService = reportService;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<MeetingSessionResponseDto>>> findByMeeting(String code, UserEntity me) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    return ResponseDto.success(this.reportService.toSessionDtos(
        this.meetingSessionRepository.findAllByMeetingIdOrderByStartedAtDesc(meeting.getId())));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<MeetingSessionResponseDto>>> findByGroup(Long groupId,
      Pageable pageable, UserEntity me) {
    if (this.groupRepository.findByIdAndIsDeletedFalse(groupId).isEmpty()) {
      return ResponseDto.notFound("Group not found");
    }
    if (!this.groupMembershipUtil.isMember(groupId, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.ACCESS_DENIED));
    }

    Page<MeetingSessionEntity> pageResult = this.meetingSessionRepository
        .findAllByMeetingGroupIdAndMeetingIsDeletedFalse(groupId,
            PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST));
    return ResponseDto.success(ResponseSpecification.<MeetingSessionResponseDto>builder()
        .page(pageResult.getNumber())
        .size(pageResult.getSize())
        .totalPages(pageResult.getTotalPages())
        .items(this.reportService.toSessionDtos(pageResult.getContent()))
        .build());
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<MeetingAttendanceResponseDto>>> findAttendance(String code, Long sessionId,
      UserEntity me) {
    return withSession(code, sessionId, me,
        session -> ResponseDto.success(this.reportService.buildAttendance(session)));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<?> exportAttendance(String code, Long sessionId, UserEntity me) {
    ResponseEntity<ResponseDto<MeetingSessionEntity>> found = withSession(code, sessionId, me,
        session -> ResponseDto.success(session));
    if (!found.getStatusCode().is2xxSuccessful()) {
      return found;
    }

    MeetingSessionEntity session = found.getBody().getData();
    String fileName = "diem-danh-" + code + "-" + FILE_TIME.format(session.getStartedAt()) + ".csv";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(fileName).build().toString())
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(this.reportService.toCsv(this.reportService.buildAttendance(session)));
  }

  /**
   * Runs the action on a session of that meeting, once the caller is known to have host rights.
   */
  private <T> ResponseEntity<ResponseDto<T>> withSession(String code, Long sessionId, UserEntity me,
      Function<MeetingSessionEntity, ResponseEntity<ResponseDto<T>>> action) {
    MeetingEntity meeting = this.meetingRepository.findByCodeAndIsDeletedFalse(code).orElse(null);
    if (meeting == null) {
      return ResponseDto.notFound("Meeting not found");
    }
    if (!this.meetingAccessUtil.hasHostRights(meeting, me.getId())) {
      return ResponseDto.forbidden(List.of(MeetingErrorCode.NOT_HOST));
    }
    MeetingSessionEntity session = this.meetingSessionRepository.findByIdAndMeetingId(sessionId, meeting.getId())
        .orElse(null);
    if (session == null) {
      return ResponseDto.notFound("Session not found");
    }
    return action.apply(session);
  }
}
