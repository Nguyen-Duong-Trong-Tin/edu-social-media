package com.eduSocialMedia.exceptions;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.eduSocialMedia.dtos.ResponseDto;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ResponseDto<Object>> handleValidationExceptions(MethodArgumentNotValidException ex) {
    List<String> errors = ex.getBindingResult()
        .getFieldErrors()
        .stream()
        .map(error -> error.getDefaultMessage())
        .toList();

    return ResponseDto.badRequest(errors);
  }

  @ExceptionHandler(UnauthorizedException.class)
  public ResponseEntity<ResponseDto<Object>> handleUnauthorized(UnauthorizedException ex) {
    return ResponseDto.unauthorized();
  }

  @ExceptionHandler(ForbiddenException.class)
  public ResponseEntity<ResponseDto<Object>> handleForbidden(ForbiddenException ex) {
    return ResponseDto.forbidden();
  }

  @ExceptionHandler(LiveKitException.class)
  public ResponseEntity<ResponseDto<Object>> handleLiveKit(LiveKitException ex) {
    // The response only says LIVEKIT_UNAVAILABLE, so keep the cause in the log
    log.warn("{}", ex.getMessage());
    return ResponseDto.serviceUnavailable(List.of("LIVEKIT_UNAVAILABLE"));
  }

  @ExceptionHandler(StorageException.class)
  public ResponseEntity<ResponseDto<Object>> handleStorage(StorageException ex) {
    log.warn("{}", ex.getMessage());
    return ResponseDto.serviceUnavailable(List.of("STORAGE_UNAVAILABLE"));
  }
}
