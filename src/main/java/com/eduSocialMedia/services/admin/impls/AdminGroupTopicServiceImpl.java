package com.eduSocialMedia.services.admin.impls;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.GroupTopicConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicCreateDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicFindDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicResponseDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicUpdateDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.AuditTargetEnum;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.GroupTopicRepository;
import com.eduSocialMedia.repositories.entities.GroupTopicEntity;
import com.eduSocialMedia.services.AuditLogService;
import com.eduSocialMedia.services.admin.AdminGroupTopicService;
import com.eduSocialMedia.utils.AuditChanges;

@Service("adminGroupTopicServiceImpl")
public class AdminGroupTopicServiceImpl implements AdminGroupTopicService {
  private final GroupTopicConverter groupTopicConverter;
  private final GroupTopicRepository groupTopicRepository;
  private final GroupRepository groupRepository;
  private final AuditLogService auditLogService;

  AdminGroupTopicServiceImpl(GroupTopicConverter groupTopicConverter, GroupTopicRepository groupTopicRepository,
      GroupRepository groupRepository, AuditLogService auditLogService) {
    this.groupTopicConverter = groupTopicConverter;
    this.groupTopicRepository = groupTopicRepository;
    this.groupRepository = groupRepository;
    this.auditLogService = auditLogService;
  }

  private String generateSlug(String name) {
    if (name == null) {
      return "";
    }
    String temp = name.toLowerCase().trim()
        .replaceAll("[^a-z0-9\\s-]", "")
        .replaceAll("[\\s-]+", "-");
    if (temp.startsWith("-")) {
      temp = temp.substring(1);
    }
    if (temp.endsWith("-")) {
      temp = temp.substring(0, temp.length() - 1);
    }
    return temp;
  }

  private String generateUniqueSlug(String name) {
    String baseSlug = generateSlug(name);
    String slug = baseSlug;
    int counter = 1;
    while (this.groupTopicRepository.findBySlug(slug).isPresent()) {
      slug = baseSlug + "-" + counter;
      counter++;
    }
    return slug;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTopicResponseDto>> create(GroupTopicCreateDto groupTopicCreateDto) {
    GroupTopicEntity topicExists = this.groupTopicRepository.findByName(groupTopicCreateDto.getName()).orElse(null);
    if (topicExists != null) {
      return ResponseDto.badRequest(List.of("Group topic name already exists"));
    }

    GroupTopicEntity groupTopicEntity = this.groupTopicConverter.toGroupTopicEntity(groupTopicCreateDto);
    groupTopicEntity.setSlug(generateUniqueSlug(groupTopicCreateDto.getName()));

    groupTopicEntity = this.groupTopicRepository.save(groupTopicEntity);
    this.auditLogService.record(AuditActionEnum.CREATE, AuditTargetEnum.GROUP_TOPIC, groupTopicEntity.getId(),
        groupTopicEntity.getName(), null);

    GroupTopicResponseDto groupTopicResponseDto = this.groupTopicConverter.toGroupTopicResponseDto(groupTopicEntity);
    return ResponseDto.created(groupTopicResponseDto);
  }

   @Override
  @Transactional
  public ResponseEntity<ResponseDto<GroupTopicResponseDto>> update(Long id, GroupTopicUpdateDto groupTopicUpdateDto) {
    GroupTopicEntity groupTopicEntity = this.groupTopicRepository.findById(id).orElse(null);
    if (groupTopicEntity == null) {
      return ResponseDto.notFound("Group topic not found");
    }
    AuditChanges changes = AuditChanges.between(groupTopicUpdateDto, groupTopicEntity);

    if (groupTopicUpdateDto.getName() != null && !groupTopicUpdateDto.getName().trim().isEmpty()
        && !groupTopicUpdateDto.getName().equals(groupTopicEntity.getName())) {
      GroupTopicEntity nameExists = this.groupTopicRepository.findByName(groupTopicUpdateDto.getName()).orElse(null);
      if (nameExists != null) {
        return ResponseDto.badRequest(List.of("Group topic name already exists"));
      }
      groupTopicEntity.setSlug(generateUniqueSlug(groupTopicUpdateDto.getName()));
    }

    this.groupTopicConverter.copyToGroupTopicEntity(groupTopicUpdateDto, groupTopicEntity);

    groupTopicEntity = this.groupTopicRepository.save(groupTopicEntity);
    this.auditLogService.recordUpdate(AuditTargetEnum.GROUP_TOPIC, groupTopicEntity.getId(), groupTopicEntity.getName(),
        changes);

    GroupTopicResponseDto groupTopicResponseDto = this.groupTopicConverter.toGroupTopicResponseDto(groupTopicEntity);
    return ResponseDto.success(groupTopicResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    GroupTopicEntity groupTopicEntity = this.groupTopicRepository.findById(id).orElse(null);
    if (groupTopicEntity == null) {
      return ResponseDto.notFound("Group topic not found");
    }

    if (this.groupRepository.existsByGroupTopicId(id)) {
      return ResponseDto.conflict(List.of("TOPIC_IN_USE"));
    }

    this.groupTopicRepository.delete(groupTopicEntity);
    this.auditLogService.record(AuditActionEnum.DELETE, AuditTargetEnum.GROUP_TOPIC, groupTopicEntity.getId(),
        groupTopicEntity.getName(), null);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupTopicResponseDto>>> find(GroupTopicFindDto query,
      Pageable pageable) {
    Specification<GroupTopicEntity> spec = this.groupTopicRepository.hasCriteria(query);
    Page<GroupTopicEntity> topicPage = this.groupTopicRepository.findAll(spec, pageable);

    List<GroupTopicEntity> items = topicPage.getContent();

    List<GroupTopicResponseDto> responseDtos = items.stream()
        .map(item -> this.groupTopicConverter.toGroupTopicResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(topicPage, responseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<GroupTopicResponseDto>> findById(Long id) {
    GroupTopicEntity groupTopicEntity = this.groupTopicRepository.findById(id).orElse(null);
    if (groupTopicEntity == null) {
      return ResponseDto.notFound("Group topic not found");
    }

    GroupTopicResponseDto groupTopicResponseDto = this.groupTopicConverter.toGroupTopicResponseDto(groupTopicEntity);
    return ResponseDto.success(groupTopicResponseDto);
  }
}
