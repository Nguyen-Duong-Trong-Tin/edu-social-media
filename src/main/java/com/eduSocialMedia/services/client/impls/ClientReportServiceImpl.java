package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.reports.ReportCreateDto;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.repositories.AbuseReportRepository;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.AbuseReportEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientReportService;
import com.eduSocialMedia.utils.AbuseReportLimitUtil;
import com.eduSocialMedia.utils.FriendshipUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.UserArticleAccessUtil;
import com.eduSocialMedia.utils.ValidationUtil;

@Service
public class ClientReportServiceImpl implements ClientReportService {
  private final AbuseReportRepository abuseReportRepository;
  private final UserRepository userRepository;
  private final UserArticleRepository userArticleRepository;
  private final GroupRepository groupRepository;
  private final GroupArticleRepository groupArticleRepository;
  private final GroupMemberRepository groupMemberRepository;
  private final UserArticleAccessUtil userArticleAccessUtil;
  private final FriendshipUtil friendshipUtil;
  private final AbuseReportLimitUtil abuseReportLimitUtil;
  private final MeetingTimeUtil meetingTimeUtil;

  ClientReportServiceImpl(AbuseReportRepository abuseReportRepository, UserRepository userRepository,
      UserArticleRepository userArticleRepository, GroupRepository groupRepository,
      GroupArticleRepository groupArticleRepository, GroupMemberRepository groupMemberRepository,
      UserArticleAccessUtil userArticleAccessUtil, FriendshipUtil friendshipUtil,
      AbuseReportLimitUtil abuseReportLimitUtil, MeetingTimeUtil meetingTimeUtil) {
    this.abuseReportRepository = abuseReportRepository;
    this.userRepository = userRepository;
    this.userArticleRepository = userArticleRepository;
    this.groupRepository = groupRepository;
    this.groupArticleRepository = groupArticleRepository;
    this.groupMemberRepository = groupMemberRepository;
    this.userArticleAccessUtil = userArticleAccessUtil;
    this.friendshipUtil = friendshipUtil;
    this.abuseReportLimitUtil = abuseReportLimitUtil;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> create(ReportCreateDto createDto, UserEntity me) {
    Boolean isMine = findIsMine(createDto, me).orElse(null);
    if (isMine == null) {
      return ResponseDto.notFound("Report target not found");
    }
    if (isMine) {
      return ResponseDto.forbidden(List.of("CANNOT_TARGET_SELF"));
    }

    // One report of mine at a time, so that two clicks cannot both find that there is none
    this.userRepository.lockAllByIds(List.of(me.getId()));
    if (this.abuseReportRepository.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(me.getId(),
        createDto.getTargetType(), createDto.getTargetId(), ReportStatusEnum.OPEN)) {
      return ResponseDto.conflict(List.of("ALREADY_REPORTED"));
    }
    if (!this.abuseReportLimitUtil.tryAcquire(me.getId(), this.meetingTimeUtil.now())) {
      return ResponseDto.tooManyRequests(List.of("TOO_MANY_REQUESTS"));
    }

    this.abuseReportRepository.save(AbuseReportEntity.builder()
        .reporter(me)
        .targetType(createDto.getTargetType())
        .targetId(createDto.getTargetId())
        .reason(createDto.getReason())
        .note(ValidationUtil.isNullOrEmpty(createDto.getNote()) ? null : createDto.getNote().trim())
        .build());
    return ResponseDto.created(null);
  }

  /** Whether the target is my own. Empty when I cannot see it, by the same rules as where it is shown. */
  private Optional<Boolean> findIsMine(ReportCreateDto dto, UserEntity me) {
    Long id = dto.getTargetId();
    return switch (dto.getTargetType()) {
      case USER -> this.userRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(id)
          .filter(user -> !this.friendshipUtil.hasBlocked(id, me.getId()))
          .map(user -> id.equals(me.getId()));
      case USER_ARTICLE -> this.userArticleRepository.findByIdAndIsDeletedFalse(id)
          .filter(article -> this.userArticleAccessUtil.isVisibleTo(article, me))
          .map(article -> article.getUser().getId().equals(me.getId()));
      case GROUP -> this.groupRepository.findByIdAndIsDeletedFalseAndIsActiveTrue(id)
          .map(group -> this.groupMemberRepository.existsByGroupIdAndUserIdAndStatusAndRoleIn(id, me.getId(),
              GroupMemberStatusEnum.APPROVED, List.of(GroupMemberRoleEnum.OWNER)));
      case GROUP_ARTICLE -> this.groupArticleRepository.findVisibleById(id)
          .map(article -> article.getAuthor() != null && article.getAuthor().getId().equals(me.getId()));
    };
  }
}
