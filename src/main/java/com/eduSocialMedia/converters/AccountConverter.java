package com.eduSocialMedia.converters;

import java.util.Collection;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eduSocialMedia.dtos.accounts.AccountCreateDto;
import com.eduSocialMedia.dtos.accounts.AccountMeResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountResponseDto;
import com.eduSocialMedia.dtos.accounts.AccountUpdateDto;
import com.eduSocialMedia.repositories.entities.AccountEntity;

@Component
public class AccountConverter {
  private final ModelMapper modelMapper;

  AccountConverter(ModelMapper modelMapper) {
    this.modelMapper = modelMapper;
  }

  public AccountEntity toAccountEntity(AccountCreateDto accountCreateDto) {
    return this.modelMapper.map(accountCreateDto, AccountEntity.class);
  }

  public AccountResponseDto toAccountResponseDto(AccountEntity accountEntity) {
    AccountResponseDto responseDto = this.modelMapper.map(accountEntity, AccountResponseDto.class);
    if (accountEntity.getRole() != null) {
      responseDto.setRoleId(accountEntity.getRole().getId());
      responseDto.setRoleName(accountEntity.getRole().getName());
    }
    return responseDto;
  }

  public AccountMeResponseDto toAccountMeResponseDto(AccountEntity accountEntity, Collection<String> permissions) {
    AccountMeResponseDto responseDto = this.modelMapper.map(accountEntity, AccountMeResponseDto.class);
    if (accountEntity.getRole() != null) {
      responseDto.setRoleId(accountEntity.getRole().getId());
      responseDto.setRoleName(accountEntity.getRole().getName());
    }
    responseDto.setPermissions(permissions.stream().sorted().toList());
    return responseDto;
  }

  public AccountEntity copyToAccountEntity(AccountUpdateDto accountUpdateDto,
      AccountEntity accountEntity) {
    this.modelMapper.map(accountUpdateDto, accountEntity);
    return accountEntity;
  }
}
