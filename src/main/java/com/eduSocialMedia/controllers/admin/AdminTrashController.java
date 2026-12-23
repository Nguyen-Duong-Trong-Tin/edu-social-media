package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.trash.TrashItemDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.enums.TrashTypeEnum;
import com.eduSocialMedia.services.admin.AdminTrashService;

@RestController
@RequestMapping("/v1/admin/trash")
public class AdminTrashController {
  private final AdminTrashService trashService;

  AdminTrashController(AdminTrashService trashService) {
    this.trashService = trashService;
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.RESTORE_DATA)
  public ResponseEntity<ResponseDto<ResponseSpecification<TrashItemDto>>> find(@RequestParam TrashTypeEnum type,
      @RequestParam(required = false) String keyword, Pageable pageable) {
    return this.trashService.find(type, keyword, pageable);
  }

  @PostMapping("/{type}/{id}/restore")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.RESTORE_DATA)
  public ResponseEntity<ResponseDto<Object>> restore(@PathVariable TrashTypeEnum type, @PathVariable Long id) {
    return this.trashService.restore(type, id);
  }
}
