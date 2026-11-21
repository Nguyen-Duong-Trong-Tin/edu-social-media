package com.eduSocialMedia.services.admin.impls;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.converters.AccountConverter;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.ResponseSpecification;
import com.eduSocialMedia.dtos.accounts.AccountCreateDto;
import com.eduSocialMedia.dtos.accounts.AccountFindDto;
import com.eduSocialMedia.dtos.accounts.AccountResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountUpdateDto;
import com.eduSocialMedia.repositories.AccountRepository;
import com.eduSocialMedia.repositories.RoleRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.RoleEntity;
import com.eduSocialMedia.services.admin.AdminAccountService;
import com.eduSocialMedia.utils.PermissionUtil;
import com.eduSocialMedia.utils.SecurityUtil;
import com.eduSocialMedia.utils.TokenVersionUtil;

@Service("adminAccountServiceImpl")
public class AdminAccountServiceImpl implements AdminAccountService {
  private final AccountConverter accountConverter;
  private final AccountRepository accountRepository;
  private final RoleRepository roleRepository;
  private final PasswordEncoder passwordEncoder;
  private final TokenVersionUtil tokenVersionUtil;
  private final PermissionUtil permissionUtil;
  private final SecurityUtil securityUtil;

  AdminAccountServiceImpl(AccountConverter accountConverter, AccountRepository accountRepository,
      RoleRepository roleRepository, PasswordEncoder passwordEncoder, TokenVersionUtil tokenVersionUtil,
      PermissionUtil permissionUtil, SecurityUtil securityUtil) {
    this.accountConverter = accountConverter;
    this.accountRepository = accountRepository;
    this.roleRepository = roleRepository;
    this.passwordEncoder = passwordEncoder;
    this.tokenVersionUtil = tokenVersionUtil;
    this.permissionUtil = permissionUtil;
    this.securityUtil = securityUtil;
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AccountResponseDto>> create(AccountCreateDto accountCreateDto) {
    AccountEntity accountUsernameExists = this.accountRepository.findByUserName(accountCreateDto.getUserName())
        .orElse(null);
    if (accountUsernameExists != null) {
      return ResponseDto.badRequest(List.of("Username already exists"));
    }

    RoleEntity roleEntity = this.roleRepository.findById(accountCreateDto.getRoleId()).orElse(null);
    if (roleEntity == null) {
      return ResponseDto.notFound("Role not found");
    }

    if (!hasAllPermissionsOf(roleEntity)) {
      return ResponseDto.forbidden(List.of("You cannot assign a role with permissions you do not have"));
    }

    AccountEntity accountEntity = this.accountConverter.toAccountEntity(accountCreateDto);
    accountEntity.setPassword(this.passwordEncoder.encode(accountCreateDto.getPassword()));
    accountEntity.setRole(roleEntity);

    accountEntity = this.accountRepository.save(accountEntity);

    AccountResponseDto accountResponseDto = this.accountConverter.toAccountResponseDto(accountEntity);
    return ResponseDto.created(accountResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<AccountResponseDto>> update(Long id, AccountUpdateDto accountUpdateDto) {
    AccountEntity accountEntity = this.accountRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (accountEntity == null) {
      return ResponseDto.notFound("Account not found");
    }

    if (!hasAllPermissionsOf(accountEntity.getRole())) {
      return ResponseDto.forbidden(List.of("You cannot edit an account with permissions you do not have"));
    }

    boolean roleChanged = accountUpdateDto.getRoleId() != null
        && !accountUpdateDto.getRoleId().equals(accountEntity.getRole().getId());
    if (roleChanged) {
      if (accountEntity.getUserName().equals(this.securityUtil.getPrincipal().subject())) {
        return ResponseDto.badRequest(List.of("You cannot change your own role"));
      }

      RoleEntity roleEntity = this.roleRepository.findById(accountUpdateDto.getRoleId()).orElse(null);
      if (roleEntity == null) {
        return ResponseDto.notFound("Role not found");
      }

      if (!hasAllPermissionsOf(roleEntity)) {
        return ResponseDto.forbidden(List.of("You cannot assign a role with permissions you do not have"));
      }
      accountEntity.setRole(roleEntity);
    }

    this.accountConverter.copyToAccountEntity(accountUpdateDto, accountEntity);

    accountEntity = this.accountRepository.save(accountEntity);

    if (roleChanged) {
      // Existing tokens were issued under the old role: force a new login and drop cached permissions
      this.tokenVersionUtil.revokeTokens(accountEntity);
      this.permissionUtil.evictAccount(accountEntity.getUserName());
    }

    AccountResponseDto accountResponseDto = this.accountConverter.toAccountResponseDto(accountEntity);
    return ResponseDto.success(accountResponseDto);
  }

  @Override
  @Transactional
  public ResponseEntity<ResponseDto<Object>> delete(Long id) {
    AccountEntity accountEntity = this.accountRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (accountEntity == null) {
      return ResponseDto.notFound("Account not found");
    }

    if (!hasAllPermissionsOf(accountEntity.getRole())) {
      return ResponseDto.forbidden(List.of("You cannot delete an account with permissions you do not have"));
    }

    accountEntity.setIsDeleted(true);
    this.tokenVersionUtil.revokeTokens(accountEntity);

    return ResponseDto.success(null);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<ResponseSpecification<AccountResponseDto>>> find(AccountFindDto query,
      Pageable pageable) {
    Specification<AccountEntity> accountSpec = this.accountRepository.hasCriteria(query);

    Page<AccountEntity> accountPage = this.accountRepository.findAll(accountSpec, pageable);

    int page = accountPage.getNumber();
    int size = accountPage.getSize();
    int totalPages = accountPage.getTotalPages();
    List<AccountEntity> items = accountPage.getContent();

    List<AccountResponseDto> accountResponseDtos = items.stream()
        .map(item -> this.accountConverter.toAccountResponseDto(item)).toList();
    ResponseSpecification<AccountResponseDto> accountResponseSpecification = ResponseSpecification
        .<AccountResponseDto>builder()
        .page(page)
        .size(size)
        .totalPages(totalPages)
        .items(accountResponseDtos)
        .build();
    return ResponseDto.success(accountResponseSpecification);
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<AccountResponseDto>> findById(Long id) {
    AccountEntity accountEntity = this.accountRepository.findByIdAndIsDeletedFalse(id).orElse(null);
    if (accountEntity == null) {
      return ResponseDto.notFound("Account not found");
    }

    AccountResponseDto accountnResponseDto = this.accountConverter.toAccountResponseDto(accountEntity);
    return ResponseDto.success(accountnResponseDto);
  }

  // Prevents privilege escalation: the caller can only hand out, or manage holders of, permissions it has itself
  private boolean hasAllPermissionsOf(RoleEntity roleEntity) {
    Set<String> myPermissions = this.permissionUtil
        .getAccountPermissionCodes(this.securityUtil.getPrincipal().subject());
    return myPermissions.containsAll(this.permissionUtil.getRolePermissionCodes(roleEntity.getId()));
  }
}
