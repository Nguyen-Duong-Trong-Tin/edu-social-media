package com.eduSocialMedia.controllers.admin;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.announcements.AnnouncementFindDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementResponseDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementSaveDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.services.admin.AdminAnnouncementService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/admin/announcements")
public class AdminAnnouncementController {
  private final AdminAnnouncementService announcementService;

  AdminAnnouncementController(AdminAnnouncementService announcementService) {
    this.announcementService = announcementService;
  }

  @PostMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.MANAGE_ANNOUNCEMENTS)
  public ResponseEntity<ResponseDto<AnnouncementResponseDto>> create(@Valid @RequestBody AnnouncementSaveDto saveDto) {
    return this.announcementService.create(saveDto);
  }

  @PutMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.MANAGE_ANNOUNCEMENTS)
  public ResponseEntity<ResponseDto<AnnouncementResponseDto>> update(@PathVariable Long id,
      @Valid @RequestBody AnnouncementSaveDto saveDto) {
    return this.announcementService.update(id, saveDto);
  }

  @DeleteMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.MANAGE_ANNOUNCEMENTS)
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long id) {
    return this.announcementService.delete(id);
  }

  @GetMapping
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.MANAGE_ANNOUNCEMENTS)
  public ResponseEntity<ResponseDto<ResponseSpecification<AnnouncementResponseDto>>> find(AnnouncementFindDto query,
      @PageableDefault(sort = "startsAt", direction = Direction.DESC) Pageable pageable) {
    return this.announcementService.find(query, pageable);
  }

  @GetMapping("/{id}")
  @Auth(value = { AuthTypeEnum.ACCOUNT }, permissions = PermissionCode.MANAGE_ANNOUNCEMENTS)
  public ResponseEntity<ResponseDto<AnnouncementResponseDto>> findById(@PathVariable Long id) {
    return this.announcementService.findById(id);
  }
}
