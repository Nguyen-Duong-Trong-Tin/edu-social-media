package com.eduSocialMedia.services.admin.impls;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.converters.UserConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleUpdateDto;
import com.eduSocialMedia.dtos.groups.GroupUpdateDto;
import com.eduSocialMedia.dtos.reports.ReportCountDto;
import com.eduSocialMedia.dtos.reports.ReportDetailDto;
import com.eduSocialMedia.dtos.reports.ReportHandleDto;
import com.eduSocialMedia.dtos.reports.ReportItemDto;
import com.eduSocialMedia.dtos.reports.ReportQueueItemDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleUpdateDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.dtos.users.UserLockDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.ReportActionEnum;
import com.eduSocialMedia.enums.ReportReasonEnum;
import com.eduSocialMedia.enums.ReportStatusEnum;
import com.eduSocialMedia.enums.ReportTargetEnum;
import com.eduSocialMedia.repositories.AbuseReportRepository;
import com.eduSocialMedia.repositories.AbuseReportRepository.QueueRow;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.entities.AbuseReportEntity;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminGroupArticleService;
import com.eduSocialMedia.services.admin.AdminGroupService;
import com.eduSocialMedia.services.admin.AdminReportService;
import com.eduSocialMedia.services.admin.AdminUserArticleService;
import com.eduSocialMedia.services.admin.AdminUserModerationService;
import com.eduSocialMedia.utils.CurrentAccountUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;
import com.eduSocialMedia.utils.QueryUtil;
import com.eduSocialMedia.utils.ReportTargetUtil;
import com.eduSocialMedia.utils.ReportTargetUtil.Target;
import com.eduSocialMedia.utils.ValidationUtil;

@Service
public class AdminReportServiceImpl implements AdminReportService {
  private static final int MAX_LABEL_LENGTH = 255;
  private static final int MAX_DETAIL_REPORTS = 100;
  // Shown to the user at login. It must not say that somebody reported them
  private static final String DEFAULT_LOCK_REASON = "Vi phạm quy định của cộng đồng";

  private final AbuseReportRepository abuseReportRepository;
  private final AccountRepository accountRepository;
  private final UserConverter userConverter;
  private final AdminUserModerationService userModerationService;
  private final AdminUserArticleService userArticleService;
  private final AdminGroupService groupService;
  private final AdminGroupArticleService groupArticleService;
  private final AuditLogService auditLogService;
  private final ReportTargetUtil reportTargetUtil;
  private final CurrentAccountUtil currentAccountUtil;
  private final MeetingTimeUtil meetingTimeUtil;

  AdminReportServiceImpl(AbuseReportRepository abuseReportRepository, AccountRepository accountRepository,
      UserConverter userConverter, AdminUserModerationService userModerationService,
      AdminUserArticleService userArticleService, AdminGroupService groupService,
      AdminGroupArticleService groupArticleService, AuditLogService auditLogService,
      ReportTargetUtil reportTargetUtil, CurrentAccountUtil currentAccountUtil, MeetingTimeUtil meetingTimeUtil) {
    this.abuseReportRepository = abuseReportRepository;
    this.accountRepository = accountRepository;
    this.userConverter = userConverter;
    this.userModerationService = userModerationService;
    this.userArticleService = userArticleService;
    this.groupService = groupService;
    this.groupArticleService = groupArticleService;
    this.auditLogService = auditLogService;
    this.reportTargetUtil = reportTargetUtil;
    this.currentAccountUtil = currentAccountUtil;
    this.meetingTimeUtil = meetingTimeUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<ReportQueueItemDto>>> findQueue(ReportStatusEnum status,
      ReportTargetEnum targetType, Long ownerId, Pageable pageable) {
    Page<QueueRow> page = this.abuseReportRepository.findQueue(status.name(),
        targetType == null ? null : targetType.name(), ownerId == null ? 0 : ownerId, QueryUtil.unsorted(pageable));

    Map<ReportTargetEnum, Map<Long, Target>> targets = new EnumMap<>(ReportTargetEnum.class);
    page.getContent().stream()
        .collect(Collectors.groupingBy(row -> ReportTargetEnum.valueOf(row.getTargetType()),
            Collectors.mapping(QueueRow::getTargetId, Collectors.toList())))
        .forEach((type, ids) -> targets.put(type, this.reportTargetUtil.findAll(type, ids)));

    return ResponseDto.success(ResponseSpecification.of(page, page.getContent().stream().map(row -> {
      ReportTargetEnum type = ReportTargetEnum.valueOf(row.getTargetType());
      Target target = targets.get(type).get(row.getTargetId());
      return ReportQueueItemDto.builder()
          .targetType(type)
          .targetId(row.getTargetId())
          .targetLabel(target == null ? null : shorten(target.label()))
          .owner(target == null ? null : toBrief(target.owner()))
          .reportCount(row.getReportCount())
          .topReason(ReportReasonEnum.valueOf(row.getTopReason()))
          .firstReportedAt(row.getFirstReportedAt())
          .lastReportedAt(row.getLastReportedAt())
          .status(status)
          .targetExists(target != null && target.exists())
          .build();
    }).toList()));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ReportCountDto>> countOpen() {
    return ResponseDto.success(new ReportCountDto(this.abuseReportRepository.countOpenTargets()));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ReportDetailDto>> findDetail(ReportTargetEnum targetType, Long targetId) {
    List<AbuseReportEntity> reports = this.abuseReportRepository.findAllAbout(targetType, targetId,
        Limit.of(MAX_DETAIL_REPORTS));
    // Without any report, this would be a way around the permission to read articles and groups
    if (reports.isEmpty()) {
      return ResponseDto.notFound("Report not found");
    }

    Map<Long, String> accountNames = this.accountRepository.findAllById(
        reports.stream().map(AbuseReportEntity::getHandledByAccountId).filter(Objects::nonNull).distinct().toList())
        .stream().collect(Collectors.toMap(AccountEntity::getId, AccountEntity::getFullName));
    ReportDetailDto detail = ReportDetailDto.builder()
        .targetType(targetType)
        .targetId(targetId)
        .openCount(this.abuseReportRepository.countByTargetTypeAndTargetIdAndStatus(targetType, targetId,
            ReportStatusEnum.OPEN))
        .reports(reports.stream().map(report -> toItem(report, accountNames)).toList())
        .build();

    Target target = this.reportTargetUtil.find(targetType, targetId);
    if (target != null) {
      detail.setTargetLabel(shorten(target.label()));
      detail.setOwner(toBrief(target.owner()));
      detail.setTargetExists(target.exists());
      detail.setIsActive(target.entity().getIsActive());
      detail.setIsOwnerActive(target.owner() == null ? null : target.owner().getIsActive());
      detail.setOwnerOtherReportCount(target.owner() == null ? null
          : this.abuseReportRepository.countOthersAboutUser(target.owner().getId(), targetType, targetId));
      detail.setContent(target.content());
      detail.setImages(target.images());
      detail.setVideos(target.videos());
      detail.setGroupId(target.group() == null ? null : target.group().getId());
      detail.setGroupName(target.group() == null ? null : target.group().getName());
      detail.setTargetCreatedAt(target.entity().getCreatedAt());
    }
    return ResponseDto.success(detail);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> handle(ReportTargetEnum targetType, Long targetId,
      ReportHandleDto handleDto) {
    ReportActionEnum action = handleDto.getAction();
    if (!isAllowed(action, targetType)) {
      return ResponseDto.conflict(List.of("ACTION_NOT_ALLOWED_FOR_TARGET"));
    }
    String permission = permissionFor(action, targetType);
    if (permission != null) {
      this.currentAccountUtil.require(permission);
    }

    List<AbuseReportEntity> reports = this.abuseReportRepository.lockOpen(targetType, targetId);
    if (reports.isEmpty()) {
      return ResponseDto.conflict(List.of("REPORT_ALREADY_HANDLED"));
    }

    Target target = this.reportTargetUtil.find(targetType, targetId);
    // These services change nothing when they answer with an error, so there is nothing to roll back
    ResponseEntity<? extends ResponseDto<?>> result = apply(targetType, targetId, target, handleDto);
    if (!result.getStatusCode().is2xxSuccessful()) {
      return withoutData(result);
    }

    Long accountId = this.currentAccountUtil.get().getId();
    LocalDateTime now = this.meetingTimeUtil.now().truncatedTo(ChronoUnit.SECONDS);
    reports.forEach(report -> report.handle(action, accountId, now));
    this.abuseReportRepository.saveAll(reports);
    this.auditLogService.record(AuditActionEnum.HANDLE_REPORT, AuditTargetEnum.valueOf(targetType.name()), targetId,
        target == null ? null : target.label(), describe(handleDto, reports.size()));
    return ResponseDto.success(null);
  }

  // They write their own line in the audit log, about what happened to the content or the user
  private ResponseEntity<? extends ResponseDto<?>> apply(ReportTargetEnum targetType, Long targetId, Target target,
      ReportHandleDto handleDto) {
    return switch (handleDto.getAction()) {
      case DISMISS -> ResponseDto.success(null);
      case HIDE_CONTENT -> switch (targetType) {
        case USER_ARTICLE ->
          this.userArticleService.update(targetId, UserArticleUpdateDto.builder().isActive(false).build());
        case GROUP -> this.groupService.update(targetId, GroupUpdateDto.builder().isActive(false).build());
        case GROUP_ARTICLE ->
          this.groupArticleService.update(targetId, GroupArticleUpdateDto.builder().isActive(false).build());
        case USER -> throw new IllegalArgumentException("A user cannot be hidden");
      };
      case DELETE_CONTENT -> switch (targetType) {
        case USER_ARTICLE -> this.userArticleService.delete(targetId);
        case GROUP -> this.groupService.delete(targetId);
        case GROUP_ARTICLE -> this.groupArticleService.delete(targetId);
        case USER -> throw new IllegalArgumentException("A user is not content");
      };
      case LOCK_USER -> target == null ? ResponseDto.notFound("User not found")
          : this.userModerationService.lock(target.owner().getId(), new UserLockDto(
              ValidationUtil.isNullOrEmpty(handleDto.getNote()) ? DEFAULT_LOCK_REASON : handleDto.getNote(),
              handleDto.getLockDays()));
    };
  }

  private static boolean isAllowed(ReportActionEnum action, ReportTargetEnum targetType) {
    return switch (action) {
      case DISMISS -> true;
      case HIDE_CONTENT, DELETE_CONTENT -> targetType != ReportTargetEnum.USER;
      case LOCK_USER -> targetType == ReportTargetEnum.USER || targetType == ReportTargetEnum.USER_ARTICLE;
    };
  }

  // On top of the permission to handle reports
  private static String permissionFor(ReportActionEnum action, ReportTargetEnum targetType) {
    boolean isUserArticle = targetType == ReportTargetEnum.USER_ARTICLE;
    return switch (action) {
      case DISMISS -> null;
      case HIDE_CONTENT -> isUserArticle ? PermissionCode.EDIT_POST : PermissionCode.EDIT_GROUPS;
      case DELETE_CONTENT -> isUserArticle ? PermissionCode.DELETE_POST : PermissionCode.DELETE_GROUPS;
      case LOCK_USER -> PermissionCode.LOCK_USERS;
    };
  }

  private static String describe(ReportHandleDto handleDto, int reportCount) {
    String detail = handleDto.getAction() + " (" + reportCount + " báo cáo)";
    return ValidationUtil.isNullOrEmpty(handleDto.getNote()) ? detail : detail + ": " + handleDto.getNote().trim();
  }

  private ReportItemDto toItem(AbuseReportEntity report, Map<Long, String> accountNames) {
    return ReportItemDto.builder()
        .id(report.getId())
        .reporter(toBrief(report.getReporter()))
        .reason(report.getReason())
        .note(report.getNote())
        .status(report.getStatus())
        .resolution(report.getResolution())
        .handledByName(accountNames.get(report.getHandledByAccountId()))
        .handledAt(report.getHandledAt())
        .createdAt(report.getCreatedAt())
        .build();
  }

  private UserBriefResponseDto toBrief(UserEntity user) {
    return user == null ? null : this.userConverter.toUserBriefResponseDto(user);
  }

  private static ResponseEntity<ResponseDto<Object>> withoutData(ResponseEntity<? extends ResponseDto<?>> response) {
    ResponseDto<?> body = response.getBody();
    return ResponseEntity.status(response.getStatusCode()).body(ResponseDto.<Object>builder()
        .status(body.getStatus())
        .message(body.getMessage())
        .errors(body.getErrors())
        .build());
  }

  private static String shorten(String label) {
    return label == null || label.length() <= MAX_LABEL_LENGTH ? label
        : label.substring(0, MAX_LABEL_LENGTH - 1) + "…";
  }
}
