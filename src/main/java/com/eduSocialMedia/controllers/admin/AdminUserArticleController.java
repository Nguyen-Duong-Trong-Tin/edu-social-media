package com.eduSocialMedia.controllers.admin;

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
import com.eduSocialMedia.dtos.BulkResultDto;
import com.eduSocialMedia.dtos.ContentBulkDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.userArticles.UserArticleCreateDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleFindDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleResponseDto;
import com.eduSocialMedia.dtos.userArticles.UserArticleUpdateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminUserArticleService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/user-articles")
public class AdminUserArticleController {
  private final AdminUserArticleService userArticleService;

  AdminUserArticleController(AdminUserArticleService userArticleService) {
    this.userArticleService = userArticleService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.CREATE_POST)
  public ResponseEntity<ResponseDto<UserArticleResponseDto>> create(@Valid @RequestBody UserArticleCreateDto createDto) {
    return this.userArticleService.create(createDto);
  }

  // The permission depends on the action: the service checks it
  @PostMapping("/bulk")
  @Auth({ AuthTypeEnum.ACCOUNT })
  public ResponseEntity<ResponseDto<BulkResultDto>> bulk(@Valid @RequestBody ContentBulkDto contentBulkDto) {
    return this.userArticleService.bulk(contentBulkDto);
  }

  @PatchMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.EDIT_POST)
  public ResponseEntity<ResponseDto<UserArticleResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody UserArticleUpdateDto updateDto) {
    return this.userArticleService.update(id, updateDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.DELETE_POST)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.userArticleService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_POSTS)
  public ResponseEntity<ResponseDto<ResponseSpecification<UserArticleResponseDto>>> find(UserArticleFindDto query,
      @PageableDefault(sort = "id", direction = Direction.DESC) Pageable pageable) {
    return this.userArticleService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.VIEW_POSTS)
  public ResponseEntity<ResponseDto<UserArticleResponseDto>> findById(@PathVariable Long id) {
    return this.userArticleService.findById(id);
  }
}
