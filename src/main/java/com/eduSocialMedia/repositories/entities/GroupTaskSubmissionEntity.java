package com.eduSocialMedia.repositories.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.eduSocialMedia.enums.GroupTaskSubmissionStatusEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "group_task_submissions")
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class GroupTaskSubmissionEntity extends BaseEntity {
  @Column(nullable = false)
  private String name;

  @Column(name = "slug", nullable = false, unique = true)
  private String slug;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(columnDefinition = "TEXT")
  private String images;

  @Column(columnDefinition = "TEXT")
  private String videos;

  @Column(columnDefinition = "TEXT")
  private String materials;

  @Column(columnDefinition = "TEXT")
  private String comment;

  @Column(name = "is_active")
  @Builder.Default
  private Boolean isActive = true;

  @Column(name = "is_deleted")
  @Builder.Default
  private Boolean isDeleted = false;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "group_task_id", nullable = false)
  private GroupTaskEntity groupTask;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(nullable = false)
  private UserEntity user;

  @Column(precision = 5, scale = 2)
  private BigDecimal score;

  @Column(name = "graded_at")
  private LocalDateTime gradedAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "graded_by")
  private UserEntity gradedBy;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  @Builder.Default
  private GroupTaskSubmissionStatusEnum status = GroupTaskSubmissionStatusEnum.SUBMITTED;
}
