package com.eduSocialMedia.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.eduSocialMedia.dtos.BulkFailureDto;
import com.eduSocialMedia.dtos.BulkResultDto;
import com.eduSocialMedia.dtos.ResponseDto;

import lombok.extern.slf4j.Slf4j;

/**
 * Does the same thing to many rows, each in a transaction of its own: one that fails does not undo the others.
 */
@Slf4j
@Component
public class BulkUtil {
  private final TransactionTemplate transactionTemplate;

  public BulkUtil(TransactionTemplate transactionTemplate) {
    this.transactionTemplate = transactionTemplate;
  }

  public ResponseEntity<ResponseDto<BulkResultDto>> run(Collection<Long> ids,
      Function<Long, ResponseEntity<? extends ResponseDto<?>>> action) {
    Set<Long> distinctIds = new LinkedHashSet<>(ids);
    List<BulkFailureDto> failed = new ArrayList<>();
    for (Long id : distinctIds) {
      String error = runOne(id, action);
      if (error != null) {
        failed.add(new BulkFailureDto(id, error));
      }
    }
    return ResponseDto.success(new BulkResultDto(distinctIds.size() - failed.size(), failed));
  }

  private String runOne(Long id, Function<Long, ResponseEntity<? extends ResponseDto<?>>> action) {
    try {
      return errorOf(this.transactionTemplate.execute(status -> action.apply(id)));
    } catch (RuntimeException ex) {
      log.warn("Bulk action failed for {}", id, ex);
      return "FAILED";
    }
  }

  private static String errorOf(ResponseEntity<? extends ResponseDto<?>> response) {
    if (response.getStatusCode().is2xxSuccessful()) {
      return null;
    }
    if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
      return "NOT_FOUND";
    }
    List<String> errors = response.getBody().getErrors();
    return errors == null || errors.isEmpty() ? response.getBody().getMessage() : errors.getFirst();
  }
}
