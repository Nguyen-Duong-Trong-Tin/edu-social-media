package com.eduSocialMedia.services.admin.impls;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.trash.TrashItemDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.enums.TrashTypeEnum;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.GroupTaskRepository;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupTaskEntity;
import com.eduSocialMedia.repositories.entities.ModeratedEntity;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminTrashService;
import com.eduSocialMedia.utils.QueryUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Predicate;

@Service
public class AdminTrashServiceImpl implements AdminTrashService {
  private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("deletedAt"), Sort.Order.desc("id"));
  private static final int MAX_LABEL_LENGTH = 255;

  private final AccountRepository accountRepository;
  private final GroupRepository groupRepository;
  private final AuditLogService auditLogService;
  private final TokenVersionUtil tokenVersionUtil;
  private final EntityManager entityManager;
  private final Map<TrashTypeEnum, Source<?>> sources;

  /**
   * @param labelField the column shown in the trash, and searched
   */
  private record Source<T extends ModeratedEntity>(Class<T> type, JpaSpecificationExecutor<T> repository,
      String labelField, Function<T, String> label, AuditTargetEnum auditTarget) {
    String labelOf(ModeratedEntity entity) {
      return this.label.apply(this.type.cast(entity));
    }
  }

  AdminTrashServiceImpl(AccountRepository accountRepository, GroupRepository groupRepository,
      AuditLogService auditLogService, TokenVersionUtil tokenVersionUtil, EntityManager entityManager,
      UserRepository userRepository, UserArticleRepository userArticleRepository,
      GroupArticleRepository groupArticleRepository, GroupTaskRepository groupTaskRepository) {
    this.accountRepository = accountRepository;
    this.groupRepository = groupRepository;
    this.auditLogService = auditLogService;
    this.tokenVersionUtil = tokenVersionUtil;
    this.entityManager = entityManager;
    this.sources = Map.of(
        TrashTypeEnum.USER, new Source<>(UserEntity.class, userRepository, "fullName", UserEntity::getFullName,
            AuditTargetEnum.USER),
        TrashTypeEnum.GROUP, new Source<>(GroupEntity.class, groupRepository, "name", GroupEntity::getName,
            AuditTargetEnum.GROUP),
        TrashTypeEnum.USER_ARTICLE, new Source<>(UserArticleEntity.class, userArticleRepository, "content",
            UserArticleEntity::getContent, AuditTargetEnum.USER_ARTICLE),
        TrashTypeEnum.GROUP_ARTICLE, new Source<>(GroupArticleEntity.class, groupArticleRepository, "name",
            GroupArticleEntity::getName, AuditTargetEnum.GROUP_ARTICLE),
        TrashTypeEnum.GROUP_TASK, new Source<>(GroupTaskEntity.class, groupTaskRepository, "name",
            GroupTaskEntity::getName, AuditTargetEnum.GROUP_TASK));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<TrashItemDto>>> find(TrashTypeEnum type, String keyword,
      Pageable pageable) {
    return ResponseDto.success(find(type, this.sources.get(type), keyword, pageable));
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> restore(TrashTypeEnum type, Long id) {
    Source<?> source = this.sources.get(type);
    // Locked, so that only one of two admins restores it
    ModeratedEntity entity = this.entityManager.find(source.type(), id, LockModeType.PESSIMISTIC_WRITE);
    if (entity == null || !Boolean.TRUE.equals(entity.getIsDeleted()) || entity.getDeletedByAccountId() == null) {
      return ResponseDto.notFound("Item not found in the trash");
    }
    String obstacle = findObstacle(entity);
    if (obstacle != null) {
      return ResponseDto.conflict(List.of(obstacle));
    }

    entity.restore();
    if (entity instanceof UserEntity user) {
      this.tokenVersionUtil.evict(user);
    }
    this.auditLogService.record(AuditActionEnum.RESTORE, source.auditTarget(), id, source.labelOf(entity), null);
    return ResponseDto.success(null);
  }

  private <T extends ModeratedEntity> ResponseSpecification<TrashItemDto> find(TrashTypeEnum type, Source<T> source,
      String keyword, Pageable pageable) {
    Specification<T> spec = (root, criteriaQuery, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();
      QueryUtil.addEqualPredicate(root, criteriaBuilder, predicates, "isDeleted", true);
      QueryUtil.addIsNotNullPredicate(root, criteriaBuilder, predicates, "deletedByAccountId");
      QueryUtil.addKeywordPredicate(root, criteriaBuilder, predicates, keyword, source.labelField());
      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
    Page<T> page = source.repository().findAll(spec, QueryUtil.sorted(pageable, NEWEST_FIRST));

    Map<Long, String> accountNames = this.accountRepository
        .findAllById(page.getContent().stream().map(ModeratedEntity::getDeletedByAccountId).distinct().toList())
        .stream().collect(Collectors.toMap(AccountEntity::getId, AccountEntity::getFullName));
    return ResponseSpecification.of(page, page.getContent().stream()
        .map(item -> new TrashItemDto(type, item.getId(), shorten(source.labelOf(item)), item.getDeletedAt(),
            accountNames.get(item.getDeletedByAccountId())))
        .toList());
  }

  // Shown to the admin as it is
  private String findObstacle(ModeratedEntity entity) {
    return switch (entity) {
      case UserArticleEntity article when isDeleted(article.getUser()) -> "Hãy khôi phục người dùng trước";
      case GroupArticleEntity article when isDeleted(article.getGroup()) -> "Hãy khôi phục nhóm trước";
      case GroupTaskEntity task when isDeleted(task.getGroup()) -> "Hãy khôi phục nhóm trước";
      case GroupEntity group when this.groupRepository.existsByNameAndIsDeletedFalse(group.getName()) ->
        "Đã có nhóm khác trùng tên. Hãy đổi tên nhóm đó trước";
      default -> null;
    };
  }

  private static boolean isDeleted(ModeratedEntity parent) {
    return Boolean.TRUE.equals(parent.getIsDeleted());
  }

  private static String shorten(String label) {
    return label == null || label.length() <= MAX_LABEL_LENGTH ? label
        : label.substring(0, MAX_LABEL_LENGTH - 1) + "…";
  }
}
