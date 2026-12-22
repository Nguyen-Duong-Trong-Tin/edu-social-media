package com.eduSocialMedia.controllers.client;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eduSocialMedia.annotations.Auth;
import com.eduSocialMedia.annotations.CurrentUser;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.blocks.BlockedUserResponseDto;
import com.eduSocialMedia.dtos.blocks.UserBlockCreateDto;
import com.eduSocialMedia.enums.AuthTypeEnum;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.client.ClientUserBlockService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/v1/blocks")
public class ClientUserBlockController {
  private final ClientUserBlockService userBlockService;

  ClientUserBlockController(ClientUserBlockService userBlockService) {
    this.userBlockService = userBlockService;
  }

  @GetMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<ResponseSpecification<BlockedUserResponseDto>>> find(
      @PageableDefault(size = 20) Pageable pageable, @CurrentUser UserEntity me) {
    return this.userBlockService.find(pageable, me);
  }

  @PostMapping
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> create(@Valid @RequestBody UserBlockCreateDto createDto,
      @CurrentUser UserEntity me) {
    return this.userBlockService.create(createDto, me);
  }

  @DeleteMapping("/{userId}")
  @Auth({ AuthTypeEnum.USER })
  public ResponseEntity<ResponseDto<Object>> delete(@PathVariable Long userId, @CurrentUser UserEntity me) {
    return this.userBlockService.delete(userId, me);
  }
}
