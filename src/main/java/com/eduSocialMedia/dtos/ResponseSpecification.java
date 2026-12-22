package com.eduSocialMedia.dtos;

import java.util.List;

import org.springframework.data.domain.Page;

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
public class ResponseSpecification <T> {
  private int page;
  private int size;
  private int totalPages;
  private List<T> items;

  public static <T> ResponseSpecification<T> of(Page<?> page, List<T> items) {
    return new ResponseSpecification<>(page.getNumber(), page.getSize(), page.getTotalPages(), items);
  }
}