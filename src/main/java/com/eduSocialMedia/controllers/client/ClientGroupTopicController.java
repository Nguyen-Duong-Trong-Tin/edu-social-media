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
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicCreateDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicFindDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicResponseDto;
import com.eduSocialMedia.dtos.groupTopics.GroupTopicUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminGroupTopicService;
import com.eduSocialMedia.services.client.ClientGroupTopicService;

import jakarta.validation.Valid;

/**
 * Admins write through the admin services here too: those fill the audit log and the trash.
 */
@RestController
@RequestMapping("/v1/group-topics")
public class ClientGroupTopicController {
  private final ClientGroupTopicService groupTopicService;
  private final AdminGroupTopicService adminGroupTopicService;

  ClientGroupTopicController(ClientGroupTopicService groupTopicService, AdminGroupTopicService adminGroupTopicService) {
    this.groupTopicService = groupTopicService;
    this.adminGroupTopicService = adminGroupTopicService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.CREATE_GROUPS)
  public ResponseEntity<ResponseDto<GroupTopicResponseDto>> create(@Valid @RequestBody GroupTopicCreateDto groupTopicCreateDto) {
    return this.adminGroupTopicService.create(groupTopicCreateDto);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupTopicResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody GroupTopicUpdateDto groupTopicUpdateDto) {
    return this.adminGroupTopicService.update(id, groupTopicUpdateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_GROUPS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.adminGroupTopicService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupTopicResponseDto>>> find(GroupTopicFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.groupTopicService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<GroupTopicResponseDto>> findById(@PathVariable Long id) {
    return this.groupTopicService.findById(id);
  }
}
