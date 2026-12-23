package com.eduSocialMedia.services.client.impls;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.eduSocialMedia.converters.UserConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.auth.ChangePasswordDto;
import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;
import com.eduSocialMedia.dtos.users.UserBriefResponseDto;
import com.eduSocialMedia.dtos.users.UserCreateDto;
import com.eduSocialMedia.dtos.users.UserFindDto;
import com.eduSocialMedia.dtos.users.UserProfileResponseDto;
import com.eduSocialMedia.dtos.users.UserResponseDto;
import com.eduSocialMedia.dtos.users.UserUpdateDto;
import com.eduSocialMedia.dtos.users.UserUploadDto;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.CloudinaryService;
import com.eduSocialMedia.services.RelationshipService;
import com.eduSocialMedia.services.client.ClientUserService;
import com.eduSocialMedia.utils.FriendshipUtil;
import com.eduSocialMedia.utils.LoginAttemptUtil;
import com.eduSocialMedia.utils.PasswordUtil;
import com.eduSocialMedia.utils.SecurityUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class ClientUserServiceImpl implements ClientUserService {
  private static final int SEARCH_MIN_LENGTH = 2;
  private static final int SEARCH_DEFAULT_LIMIT = 10;
  private static final int SEARCH_MAX_LIMIT = 20;

  private final UserConverter userConverter;
  private final CloudinaryService cloudinaryService;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final SecurityUtil securityUtil;
  private final TokenVersionUtil tokenVersionUtil;
  private final FriendshipUtil friendshipUtil;
  private final RelationshipService relationshipService;
  private final PasswordUtil passwordUtil;

  ClientUserServiceImpl(UserConverter userConverter, CloudinaryService cloudinaryService, UserRepository userRepository,
      PasswordEncoder passwordEncoder, SecurityUtil securityUtil, TokenVersionUtil tokenVersionUtil,
      FriendshipUtil friendshipUtil, RelationshipService relationshipService, PasswordUtil passwordUtil) {
    this.userConverter = userConverter;
    this.cloudinaryService = cloudinaryService;
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.securityUtil = securityUtil;
    this.tokenVersionUtil = tokenVersionUtil;
    this.friendshipUtil = friendshipUtil;
    this.relationshipService = relationshipService;
    this.passwordUtil = passwordUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<UserResponseDto>> create(UserCreateDto userCreateDto) {
    UserEntity userExists = this.userRepository.findByEmail(userCreateDto.getEmail()).orElse(null);
    if (userExists != null) {
      return ResponseDto.badRequest(List.of("Email already exists"));
    }

    UserEntity userEntity = this.userConverter.toUserEntity(userCreateDto);
    userEntity.setPassword(this.passwordEncoder.encode(userCreateDto.getPassword()));
    userEntity.setSlug(generateUniqueSlug(userCreateDto.getFullName()));
    userEntity.setIsActive(true);
    userEntity.setIsDeleted(false);

    userEntity = this.userRepository.save(userEntity);

    UserResponseDto userResponseDto = this.userConverter.toUserResponseDto(userEntity);
    return ResponseDto.created(userResponseDto);
  }

  // Not @Transactional: the new URL must be committed before the old image is deleted from Cloudinary,
  // and a DB connection should not be held during the upload
  @Override
  public ResponseEntity<ResponseDto<UserResponseDto>> upload(UserUploadDto userUploadDto, MultipartFile file) {
    ResponseEntity<ResponseDto<UserResponseDto>> checkPermission =
        this.securityUtil.validateUserOwnership(userUploadDto.getUserId());
    if (checkPermission != null) {
      return checkPermission;
    }

    String contentType = file.getContentType();
    if (contentType == null || !contentType.startsWith("image/")) {
      return ResponseDto.badRequest(List.of("File must be an image"));
    }

    UserEntity userEntity = this.userRepository.findByIdAndIsDeletedFalse(userUploadDto.getUserId()).orElse(null);
    if (userEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    String oldUrl = null;
    switch (userUploadDto.getType()) {
      case AVATAR:
        oldUrl = userEntity.getAvatar();
        break;
      case COVER_PHOTO:
        oldUrl = userEntity.getCoverPhoto();
        break;
      default:
        return ResponseDto.badRequest(List.of("Invalid upload type"));
    }

    String url = this.cloudinaryService.uploadFile(file);
    switch (userUploadDto.getType()) {
      case AVATAR:
        userEntity.setAvatar(url);
        break;
      case COVER_PHOTO:
        userEntity.setCoverPhoto(url);
        break;
    }

    userEntity = this.userRepository.save(userEntity);

    // Only remove the old image once the new one is uploaded and saved
    if (oldUrl != null && !oldUrl.trim().isEmpty()) {
      try {
        this.cloudinaryService.deleteFileIfExists(oldUrl);
      } catch (RuntimeException e) {
        // New image is already saved; an orphaned old file should not fail the request
      }
    }

    UserResponseDto userResponseDto = this.userConverter.toUserResponseDto(userEntity);
    return ResponseDto.success(userResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<UserResponseDto>> update(Long id, UserUpdateDto userUpdateDto) {
    ResponseEntity<ResponseDto<UserResponseDto>> checkPermission = this.securityUtil.validateUserOwnership(id);
    if (checkPermission != null) {
      return checkPermission;
    }

    UserEntity userEntity = this.userRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (userEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    if (userUpdateDto.getFullName() != null && !userUpdateDto.getFullName().trim().isEmpty()
        && !userUpdateDto.getFullName().equals(userEntity.getFullName())) {
      userEntity.setSlug(generateUniqueSlug(userUpdateDto.getFullName()));
    }

    this.userConverter.copyToUserEntity(userUpdateDto, userEntity);

    userEntity = this.userRepository.save(userEntity);

    UserResponseDto userResponseDto = this.userConverter.toUserResponseDto(userEntity);
    return ResponseDto.success(userResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    UserEntity userEntity = this.userRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (userEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    userEntity.setIsDeleted(true);
    this.tokenVersionUtil.revokeTokens(userEntity);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<UserResponseDto>>> find(UserFindDto query,
      Pageable pageable) {
    Specification<UserEntity> userSpec = this.userRepository.hasCriteria(query);
    Page<UserEntity> userPage = this.userRepository.findAll(userSpec, pageable);

    List<UserEntity> items = userPage.getContent();

    List<UserResponseDto> userResponseDtos = items.stream()
        .map(item -> this.userConverter.toUserResponseDto(item)).toList();
    return ResponseDto.success(ResponseSpecification.of(userPage, userResponseDtos));
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<UserResponseDto>> findById(Long id) {
    UserEntity userEntity = this.userRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (userEntity == null) {
      return ResponseDto.notFound("User not found");
    }

    UserResponseDto userResponseDto = this.userConverter.toUserResponseDto(userEntity);
    return ResponseDto.success(userResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> changePassword(ChangePasswordDto dto, UserEntity me) {
    ResponseEntity<ResponseDto<Object>> error = this.passwordUtil.checkChange(LoginAttemptUtil.USER_SCOPE,
        me.getEmail(), me.getPassword(), dto);
    if (error != null) {
      return error;
    }

    me.setPassword(this.passwordUtil.encode(dto.getNewPassword()));
    this.tokenVersionUtil.revokeTokens(me);
    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<UserBriefResponseDto>>> search(String q, Integer limit, UserEntity me) {
    String keyword = q == null ? "" : q.trim();
    if (keyword.length() < SEARCH_MIN_LENGTH) {
      return ResponseDto.success(List.of());
    }

    int size = limit == null ? SEARCH_DEFAULT_LIMIT : Math.clamp(limit, 1, SEARCH_MAX_LIMIT);
    // The name matches anywhere; the email only when typed in full, so emails cannot be guessed piece by piece
    List<UserEntity> users = this.userRepository.searchActive("%" + QueryUtil.escapeLike(keyword) + "%",
        keyword.toLowerCase(Locale.ROOT), me.getId(), Limit.of(size));
    return ResponseDto.success(users.stream().map(this.userConverter::toUserBriefResponseDto).toList());
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<UserProfileResponseDto>> findProfile(String slug, UserEntity me) {
    UserEntity user = this.userRepository.findBySlugAndIsDeletedFalseAndIsActiveTrue(slug).orElse(null);
    // Whoever I blocked is still shown to me, so that I can unblock them
    if (user == null || this.friendshipUtil.hasBlocked(user.getId(), me.getId())) {
      return ResponseDto.notFound("User not found");
    }

    RelationshipResponseDto relationship = this.relationshipService.get(me.getId(), user.getId());
    return ResponseDto.success(UserProfileResponseDto.builder()
        .id(user.getId())
        .fullName(user.getFullName())
        .slug(user.getSlug())
        .avatar(user.getAvatar())
        .coverPhoto(user.getCoverPhoto())
        .bio(user.getBio())
        .createdAt(user.getCreatedAt())
        .friendCount(relationship.getFriendCount())
        .mutualFriendCount(relationship.getMutualFriendCount())
        .relationship(relationship)
        .build());
  }

  private String generateSlug(String fullName) {
    if (fullName == null) {
      return "";
    }
    String temp = fullName.toLowerCase().trim()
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

  private String generateUniqueSlug(String fullName) {
    String baseSlug = generateSlug(fullName);
    String slug = baseSlug;
    int counter = 1;
    while (this.userRepository.findBySlug(slug).isPresent()) {
      slug = baseSlug + "-" + counter;
      counter++;
    }
    return slug;
  }
}
