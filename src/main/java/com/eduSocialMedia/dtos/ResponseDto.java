package com.eduSocialMedia.dtos;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class ResponseDto<T> {
  private Integer status;
  private String message;
  private List<String> errors;
  private T data;

  public static <T> ResponseEntity<ResponseDto<T>> created(T data) {
    return ResponseEntity.status(HttpStatus.CREATED).body(ResponseDto.<T>builder()
        .status(201)
        .message("Created successfully")
        .data(data)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> badRequest(List<String> errors) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ResponseDto.<T>builder()
        .status(400)
        .message("Bad Request")
        .errors(errors)
        .data(null)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ResponseDto.<T>builder()
        .status(401)
        .message("Unauthorized")
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> forbidden() {
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ResponseDto.<T>builder()
        .status(403)
        .message("Forbidden")
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> forbidden(List<String> errors) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ResponseDto.<T>builder()
        .status(403)
        .message("Forbidden")
        .errors(errors)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> notFound(String message) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ResponseDto.<T>builder()
        .status(404)
        .message(message)
        .data(null)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> conflict(List<String> errors) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(ResponseDto.<T>builder()
        .status(409)
        .message("Conflict")
        .errors(errors)
        .data(null)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> success(T data) {
    return ResponseEntity.status(HttpStatus.OK).body(ResponseDto.<T>builder()
        .status(200)
        .message("Success")
        .data(data)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> tooManyRequests(List<String> errors) {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(ResponseDto.<T>builder()
        .status(429)
        .message("Too Many Requests")
        .errors(errors)
        .data(null)
        .build());
  }

  public static <T> ResponseEntity<ResponseDto<T>> serviceUnavailable(List<String> errors) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ResponseDto.<T>builder()
        .status(503)
        .message("Service Unavailable")
        .errors(errors)
        .data(null)
        .build());
  }
}
