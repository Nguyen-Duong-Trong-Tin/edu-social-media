package com.eduSocialMedia.utils;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.eduSocialMedia.enums.ReportTargetEnum;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.ModeratedEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

/**
 * Loads what was reported, whatever its type, with one or two queries per type.
 */
@Component
public class ReportTargetUtil {
  private final UserRepository userRepository;
  private final UserArticleRepository userArticleRepository;
  private final GroupRepository groupRepository;
  private final GroupArticleRepository groupArticleRepository;
  private final GroupMemberRepository groupMemberRepository;

  /**
   * @param entity may be deleted
   * @param owner who is responsible for it, may be null
   * @param group only for a group article
   */
  public record Target(ModeratedEntity entity, String label, UserEntity owner, String content, String images,
      String videos, GroupEntity group) {
    public boolean exists() {
      return !Boolean.TRUE.equals(this.entity.getIsDeleted());
    }
  }

  public ReportTargetUtil(UserRepository userRepository, UserArticleRepository userArticleRepository,
      GroupRepository groupRepository, GroupArticleRepository groupArticleRepository,
      GroupMemberRepository groupMemberRepository) {
    this.userRepository = userRepository;
    this.userArticleRepository = userArticleRepository;
    this.groupRepository = groupRepository;
    this.groupArticleRepository = groupArticleRepository;
    this.groupMemberRepository = groupMemberRepository;
  }

  /** By id. Those that no longer have a row are missing. */
  public Map<Long, Target> findAll(ReportTargetEnum type, Collection<Long> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return switch (type) {
      case USER -> byId(this.userRepository.findAllById(ids),
          user -> new Target(user, user.getFullName(), user, user.getBio(), user.getAvatar(), null, null));
      case USER_ARTICLE -> byId(this.userArticleRepository.findAllWithUserByIds(ids),
          article -> new Target(article, article.getContent(), article.getUser(), article.getContent(),
              article.getImages(), article.getVideos(), null));
      case GROUP -> {
        Map<Long, UserEntity> owners = new HashMap<>();
        for (GroupMemberEntity owner : this.groupMemberRepository.findOwnersWithUser(ids)) {
          owners.putIfAbsent(owner.getGroup().getId(), owner.getUser());
        }
        yield byId(this.groupRepository.findAllById(ids), group -> new Target(group, group.getName(),
            owners.get(group.getId()), group.getDescription(), group.getAvatar(), null, null));
      }
      case GROUP_ARTICLE -> byId(this.groupArticleRepository.findAllWithGroupAndAuthorByIds(ids),
          article -> new Target(article, article.getName(), article.getAuthor(), article.getDescription(),
              article.getImages(), article.getVideos(), article.getGroup()));
    };
  }

  public Target find(ReportTargetEnum type, Long id) {
    return findAll(type, List.of(id)).get(id);
  }

  private static <T extends ModeratedEntity> Map<Long, Target> byId(List<T> entities, Function<T, Target> toTarget) {
    return entities.stream().collect(Collectors.toMap(ModeratedEntity::getId, toTarget));
  }
}
