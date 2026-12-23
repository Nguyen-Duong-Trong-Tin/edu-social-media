package com.eduSocialMedia.controllers.client;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupTasks.GroupTaskCreateDto;
import com.eduSocialMedia.dtos.groupTasks.GroupTaskFindDto;
import com.eduSocialMedia.dtos.groupTasks.GroupTaskResponseDto;
import com.eduSocialMedia.dtos.groupTasks.GroupTaskUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminGroupTaskService;
import com.eduSocialMedia.services.client.ClientGroupTaskService;

import jakarta.validation.Valid;

/**
 * Admins write through the admin services here too: those fill the audit log and the trash.
 */
@RestController
@RequestMapping("/v1/group-tasks")
public class ClientGroupTaskController {
  private final ClientGroupTaskService groupTaskService;
  private final AdminGroupTaskService adminGroupTaskService;

  ClientGroupTaskController(ClientGroupTaskService groupTaskService, AdminGroupTaskService adminGroupTaskService) {
    this.groupTaskService = groupTaskService;
    this.adminGroupTaskService = adminGroupTaskService;
  }

  // Only the group's owner or teachers; admins create tasks through /v1/admin/group-tasks
  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<GroupTaskResponseDto>> create(@Valid @RequestBody GroupTaskCreateDto createDto,
      @CurrentUser UserEntity me) {
    return this.groupTaskService.create(createDto, me);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupTaskResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody GroupTaskUpdateDto updateDto) {
    return this.adminGroupTaskService.update(id, updateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_GROUPS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.adminGroupTaskService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupTaskResponseDto>>> find(GroupTaskFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.groupTaskService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<GroupTaskResponseDto>> findById(@PathVariable Long id) {
    return this.groupTaskService.findById(id);
  }
}
