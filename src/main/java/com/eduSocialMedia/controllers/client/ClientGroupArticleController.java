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
import com.eduSocialMedia.dtos.groupArticles.GroupArticleCreateDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleFindDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleResponseDto;
import com.eduSocialMedia.dtos.groupArticles.GroupArticleUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminGroupArticleService;
import com.eduSocialMedia.services.client.ClientGroupArticleService;

import jakarta.validation.Valid;

/**
 * Admins write through the admin services here too: those fill the audit log and the trash.
 */
@RestController
@RequestMapping("/v1/group-articles")
public class ClientGroupArticleController {
  private final ClientGroupArticleService groupArticleService;
  private final AdminGroupArticleService adminGroupArticleService;

  ClientGroupArticleController(ClientGroupArticleService groupArticleService,
      AdminGroupArticleService adminGroupArticleService) {
    this.groupArticleService = groupArticleService;
    this.adminGroupArticleService = adminGroupArticleService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.CREATE_GROUPS)
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> create(@Valid @RequestBody GroupArticleCreateDto createDto) {
    return this.adminGroupArticleService.create(createDto);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_GROUPS)
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody GroupArticleUpdateDto updateDto) {
    return this.adminGroupArticleService.update(id, updateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_GROUPS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.adminGroupArticleService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<ResponseSpecification<GroupArticleResponseDto>>> find(GroupArticleFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.groupArticleService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT, AuthTypeEnum.USER }, permissions = PermissionCode.VIEW_GROUPS)
  public ResponseEntity<ResponseDto<GroupArticleResponseDto>> findById(@PathVariable Long id) {
    return this.groupArticleService.findById(id);
  }
}
