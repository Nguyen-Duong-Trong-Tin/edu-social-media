package com.eduSocialMedia.services.admin.impls;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.RoleConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.roles.RoleAddPermissionsDto;
import com.eduSocialMedia.dtos.roles.RoleCreateDto;
import com.eduSocialMedia.dtos.roles.RoleFindDto;
import com.eduSocialMedia.dtos.roles.RoleRemovePermissionsDto;
import com.eduSocialMedia.dtos.roles.RoleReplacePermissionsDto;
import com.eduSocialMedia.dtos.roles.RoleResponseDto;
import com.eduSocialMedia.dtos.roles.RoleUpdateDto;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.PermissionRepository;
import com.eduSocialMedia.repositories.RoleRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.PermissionEntity;
import com.eduSocialMedia.repositories.entities.RoleEntity;
import com.eduSocialMedia.services.admin.AdminRoleService;
import com.eduSocialMedia.utils.PermissionUtil;
import com.eduSocialMedia.utils.SecurityUtil;

@Service("adminRoleServiceImpl")
public class AdminRoleServiceImpl implements AdminRoleService {
  private final RoleConverter roleConverter;
  private final RoleRepository roleRepository;
  private final PermissionRepository permissionRepository;
  private final AccountRepository accountRepository;
  private final PermissionUtil permissionUtil;
  private final SecurityUtil securityUtil;

  AdminRoleServiceImpl(RoleConverter roleConverter, RoleRepository roleRepository,
      PermissionRepository permissionRepository, AccountRepository accountRepository, PermissionUtil permissionUtil,
      SecurityUtil securityUtil) {
    this.roleConverter = roleConverter;
    this.roleRepository = roleRepository;
    this.permissionRepository = permissionRepository;
    this.accountRepository = accountRepository;
    this.permissionUtil = permissionUtil;
    this.securityUtil = securityUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RoleResponseDto>> create(RoleCreateDto roleCreateDto) {
    RoleEntity roleEntity = this.roleConverter.toRoleEntity(roleCreateDto);

    roleEntity = this.roleRepository.save(roleEntity);

    RoleResponseDto roleResponseDto = this.roleConverter.toRoleResponseDto(roleEntity);

    return ResponseDto.success(roleResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RoleResponseDto>> addPermissions(Long id,
      RoleAddPermissionsDto roleAddPermissionsDto) {
    RoleEntity roleEntity = this.roleRepository.findById(id).orElse(null);
    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    List<PermissionEntity> permissionEntities = this.permissionRepository
        .findAllById(roleAddPermissionsDto.getPermissionIds());
    if (permissionEntities.size() != roleAddPermissionsDto.getPermissionIds().size()) {
      return ResponseDto.notFound("Some permissions not found");
    }

    List<String> errors = checkPermissionChange(roleEntity, permissionEntities);
    if (errors != null) {
      return ResponseDto.forbidden(errors);
    }

    Set<PermissionEntity> permissionsToAdd = new HashSet<>(permissionEntities);
    roleEntity.getPermissions().addAll(permissionsToAdd);

    roleEntity = this.roleRepository.save(roleEntity);
    this.permissionUtil.evictAll();

    RoleResponseDto roleResponseDto = this.roleConverter.toRoleResponseDto(roleEntity);
    return ResponseDto.success(roleResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RoleResponseDto>> update(Long id, RoleUpdateDto roleUpdateDto) {
    RoleEntity roleEntity = this.roleRepository.findById(id).orElse(null);

    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    this.roleConverter.copyToRoleEntity(roleUpdateDto, roleEntity);
    roleEntity = this.roleRepository.save(roleEntity);

    RoleResponseDto roleResponseDto = this.roleConverter.toRoleResponseDto(roleEntity);
    return ResponseDto.success(roleResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RoleResponseDto>> replacePermissions(Long id,
      RoleReplacePermissionsDto roleReplacePermissionsDto) {
    RoleEntity roleEntity = this.roleRepository.findById(id).orElse(null);
    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    List<PermissionEntity> permissionEntities = this.permissionRepository
        .findAllById(roleReplacePermissionsDto.getPermissionIds());
    if (permissionEntities.size() != roleReplacePermissionsDto.getPermissionIds().size()) {
      return ResponseDto.notFound("Some permissions not found");
    }

    List<String> errors = checkPermissionChange(roleEntity, permissionEntities);
    if (errors != null) {
      return ResponseDto.forbidden(errors);
    }

    Set<PermissionEntity> newPermissions = new HashSet<>(permissionEntities);
    roleEntity.setPermissions(newPermissions);

    roleEntity = this.roleRepository.save(roleEntity);
    this.permissionUtil.evictAll();

    RoleResponseDto roleResponseDto = this.roleConverter.toRoleResponseDto(roleEntity);
    return ResponseDto.success(roleResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    RoleEntity roleEntity = this.roleRepository.findById(id).orElse(null);

    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    if (this.accountRepository.existsByRoleId(id)) {
      return ResponseDto.badRequest(List.of("Role is assigned to accounts and cannot be deleted"));
    }

    this.roleRepository.delete(roleEntity);
    return ResponseDto.success(null);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<RoleResponseDto>> removePermissions(Long id,
      RoleRemovePermissionsDto roleRemovePermissionsDto) {
    RoleEntity roleEntity = this.roleRepository.findById(id).orElse(null);
    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    List<PermissionEntity> permissionEntities = this.permissionRepository
        .findAllById(roleRemovePermissionsDto.getPermissionIds());
    if (permissionEntities.size() != roleRemovePermissionsDto.getPermissionIds().size()) {
      return ResponseDto.notFound("Some permissions not found");
    }

    List<String> errors = checkPermissionChange(roleEntity, List.of());
    if (errors != null) {
      return ResponseDto.forbidden(errors);
    }

    Set<PermissionEntity> permissionsToRemove = new HashSet<>(permissionEntities);
    roleEntity.getPermissions().removeAll(permissionsToRemove);

    roleEntity = this.roleRepository.save(roleEntity);
    this.permissionUtil.evictAll();

    RoleResponseDto roleResponseDto = this.roleConverter.toRoleResponseDto(roleEntity);
    return ResponseDto.success(roleResponseDto);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<RoleResponseDto>>> find(RoleFindDto query,
      Pageable pageable) {
    Specification<RoleEntity> roleSpec = this.roleRepository.hasCriteria(query);

    Page<RoleEntity> rolePage = this.roleRepository.findAll(roleSpec, pageable);

    int page = rolePage.getNumber();
    int size = rolePage.getSize();
    int totalPages = rolePage.getTotalPages();
    List<RoleEntity> items = rolePage.getContent();

    List<RoleResponseDto> roleResponseDtos = items.stream()
        .map(item -> this.roleConverter.toRoleResponseDto(item)).toList();
    ResponseSpecification<RoleResponseDto> roleResponseSpecification = ResponseSpecification
        .<RoleResponseDto>builder()
        .page(page)
        .size(size)
        .totalPages(totalPages)
        .items(roleResponseDtos)
        .build();
    return ResponseDto.success(roleResponseSpecification);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<RoleResponseDto>> findById(Long id) {
    RoleEntity roleEntity = this.roleRepository.findById(id).orElse(null);
    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    RoleResponseDto roleResponseDto = this.roleConverter.toRoleResponseDto(roleEntity);
    return ResponseDto.success(roleResponseDto);
  }

  /**
   * Prevents privilege escalation through role permissions: the caller cannot change its own role,
   * a role holding permissions the caller lacks, or grant permissions it does not have.
   * Returns the errors, or null if the change is allowed.
   */
  private List<String> checkPermissionChange(RoleEntity roleEntity, Collection<PermissionEntity> granted) {
    String userName = this.securityUtil.getPrincipal().subject();
    AccountEntity me = this.accountRepository.findByUserName(userName).orElseThrow();
    if (me.getRole().getId().equals(roleEntity.getId())) {
      return List.of("You cannot change the permissions of your own role");
    }

    Set<String> myPermissions = this.permissionUtil.getAccountPermissionCodes(userName);
    if (!myPermissions.containsAll(this.permissionUtil.getRolePermissionCodes(roleEntity.getId()))) {
      return List.of("You cannot change a role that has permissions you do not have");
    }

    if (granted.stream().anyMatch(permission -> !myPermissions.contains(permission.getCode()))) {
      return List.of("You cannot grant permissions you do not have");
    }

    return null;
  }
}
