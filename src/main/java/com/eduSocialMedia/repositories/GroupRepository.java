package com.eduSocialMedia.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eduSocialMedia.repositories.customs.GroupRepositoryCustom;
import com.eduSocialMedia.repositories.entities.GroupEntity;

import jakarta.persistence.LockModeType;

public interface GroupRepository extends JpaRepository<GroupEntity, Long>, JpaSpecificationExecutor<GroupEntity>, GroupRepositoryCustom {
  Optional<GroupEntity> findBySlug(String slug);

  Optional<GroupEntity> findBySlugAndIsDeletedFalseAndIsActiveTrue(String slug);

  Optional<GroupEntity> findByNameAndIsDeletedFalse(String name);

  boolean existsByNameAndIsDeletedFalse(String name);

  Optional<GroupEntity> findByIdAndIsDeletedFalse(Long id);

  /** Also when the group is in the trash. */
  boolean existsByGroupTopicId(Long groupTopicId);

  Optional<GroupEntity> findByIdAndIsDeletedFalseAndIsActiveTrue(Long id);

  /**
   * Locks the row until the transaction ends. Whoever changes or removes an owner takes this lock first, so that two
   * admins together cannot leave the group without one.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select g from GroupEntity g where g.id = :id and g.isDeleted = false")
  Optional<GroupEntity> lockById(@Param("id") Long id);

  /** Hidden ones too. For the pattern see QueryUtil.containsPattern. */
  @Query("select g from GroupEntity g join fetch g.groupTopic where g.isDeleted = false"
      + " and g.name ilike :pattern escape '!' order by g.name asc, g.id asc")
  List<GroupEntity> searchForAdmin(@Param("pattern") String pattern, Limit limit);

  // Every response names them
  @Override
  @EntityGraph(attributePaths = { "groupTopic" })
  Page<GroupEntity> findAll(Specification<GroupEntity> spec, Pageable pageable);
}
