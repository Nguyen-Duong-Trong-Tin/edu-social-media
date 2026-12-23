package com.eduSocialMedia.utils;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.util.List;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Set;

import jakarta.persistence.criteria.CriteriaBuilder;

public class QueryUtil {
  /** Escape character to pass to LIKE along with a pattern built with escapeLike. */
  public static final char LIKE_ESCAPE = '!';

  private static final int MAX_PAGE_SIZE = 50;
  private static final int MAX_ADMIN_PAGE_SIZE = 100;

  /** Pattern for "contains the keyword". Matches everything when there is none. */
  public static String containsPattern(String keyword) {
    return ValidationUtil.isNullOrEmpty(keyword) ? "%" : "%" + escapeLike(keyword.trim()) + "%";
  }

  /** For queries with an order of their own: drops the requested sort, and limits the page size to 50. */
  public static Pageable unsorted(Pageable pageable) {
    return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));
  }

  /** Like unsorted, for queries whose order is always the same. */
  public static Pageable sorted(Pageable pageable, Sort sort) {
    return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), MAX_PAGE_SIZE), sort);
  }

  /**
   * For lists sorted by the columns the caller picks. Other columns are dropped: sorting by one, e.g. the password,
   * tells something about its values. The newest come first otherwise, and pages have at most 100 rows.
   */
  public static Pageable sortedBy(Pageable pageable, Set<String> allowed) {
    List<Sort.Order> orders = new ArrayList<>(
        pageable.getSort().stream().filter(order -> allowed.contains(order.getProperty())).toList());
    orders.add(Sort.Order.desc("id"));
    return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), MAX_ADMIN_PAGE_SIZE),
        Sort.by(orders));
  }

  // Makes %, _ and the escape character itself match literally
  public static String escapeLike(String value) {
    return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }

  // --- LIKE (for partial string matching) ---
  public static <T> void addLikePredicate(
      Root<T> root,
      CriteriaBuilder cb,
      List<Predicate> predicates,
      String fieldName,
      String fieldValue) {

    if (!ValidationUtil.isNullOrEmpty(fieldValue)) {
      predicates.add(cb.like(
          cb.lower(root.get(fieldName)),
          "%" + fieldValue.toLowerCase() + "%"));
    }
  }

  // --- LIKE STARTS WITH ---
  public static <T> void addLikeStartsWithPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          String fieldValue) {

      if (!ValidationUtil.isNullOrEmpty(fieldValue)) {
          predicates.add(cb.like(
                  cb.lower(root.get(fieldName)),
                  fieldValue.toLowerCase() + "%"));
      }
  }

  // --- LIKE ENDS WITH ---
  public static <T> void addLikeEndsWithPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          String fieldValue) {

      if (!ValidationUtil.isNullOrEmpty(fieldValue)) {
          predicates.add(cb.like(
                  cb.lower(root.get(fieldName)),
                  "%" + fieldValue.toLowerCase()));
      }
  }

  // --- KEYWORD (contained in any of the fields, wildcards match literally) ---
  public static <T> void addKeywordPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String keyword,
          String... fieldNames) {

      if (!ValidationUtil.isNullOrEmpty(keyword)) {
          String pattern = containsPattern(keyword).toLowerCase();
          predicates.add(cb.or(Arrays.stream(fieldNames)
                  .map(fieldName -> cb.like(cb.lower(root.get(fieldName)), pattern, '!'))
                  .toArray(Predicate[]::new)));
      }
  }

  // --- EQUAL (Boolean, Integer, Long, Enum, exact String) ---
  public static <T> void addEqualPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          Object fieldValue) {

      if (fieldValue != null) {
          if (fieldValue instanceof String && ValidationUtil.isNullOrEmpty((String) fieldValue)) {
              return;
          }
          predicates.add(cb.equal(root.get(fieldName), fieldValue));
      }
  }

  // --- Case-insensitive String equality ---
  public static <T> void addEqualIgnoreCasePredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          String fieldValue) {

      if (!ValidationUtil.isNullOrEmpty(fieldValue)) {
          predicates.add(cb.equal(cb.lower(root.get(fieldName)), fieldValue.toLowerCase()));
      }
  }

  // --- NOT EQUAL ---
  public static <T> void addNotEqualPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          Object fieldValue) {

      if (fieldValue != null) {
          if (fieldValue instanceof String && ValidationUtil.isNullOrEmpty((String) fieldValue)) {
              return;
          }
          predicates.add(cb.notEqual(root.get(fieldName), fieldValue));
      }
  }

  // --- IN (Lists of IDs, Enums, etc.) ---
  public static <T> void addInPredicate(
          Root<T> root,
          List<Predicate> predicates,
          String fieldName,
          Collection<?> fieldValues) {

      if (fieldValues != null && !fieldValues.isEmpty()) {
          predicates.add(root.get(fieldName).in(fieldValues));
      }
  }

  // --- GREATER THAN OR EQUAL TO ---
  public static <T, Y extends Comparable<? super Y>> void addGreaterThanOrEqualToPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          Y fieldValue) {

      if (fieldValue != null) {
          predicates.add(cb.greaterThanOrEqualTo(root.get(fieldName), fieldValue));
      }
  }

  // --- LESS THAN OR EQUAL TO ---
  public static <T, Y extends Comparable<? super Y>> void addLessThanOrEqualToPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          Y fieldValue) {

      if (fieldValue != null) {
          predicates.add(cb.lessThanOrEqualTo(root.get(fieldName), fieldValue));
      }
  }

  // --- BETWEEN (range queries) ---
  public static <T, Y extends Comparable<? super Y>> void addBetweenPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          Y startValue,
          Y endValue) {

      if (startValue != null && endValue != null) {
          predicates.add(cb.between(root.get(fieldName), startValue, endValue));
      } else if (startValue != null) {
          predicates.add(cb.greaterThanOrEqualTo(root.get(fieldName), startValue));
      } else if (endValue != null) {
          predicates.add(cb.lessThanOrEqualTo(root.get(fieldName), endValue));
      }
  }

  // --- DAYS (both included, either may be null) ---
  public static <T> void addDaysPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName,
          LocalDate from,
          LocalDate to) {

      if (from != null) {
          predicates.add(cb.greaterThanOrEqualTo(root.get(fieldName), from.atStartOfDay()));
      }
      if (to != null) {
          predicates.add(cb.lessThan(root.get(fieldName), to.plusDays(1).atStartOfDay()));
      }
  }

  // --- IS NULL / IS NOT NULL ---
  public static <T> void addIsNullPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName) {

      predicates.add(cb.isNull(root.get(fieldName)));
  }

  public static <T> void addIsNotNullPredicate(
          Root<T> root,
          CriteriaBuilder cb,
          List<Predicate> predicates,
          String fieldName) {

      predicates.add(cb.isNotNull(root.get(fieldName)));
  }

  // --- Combine predicates with AND / OR ---
  public static Predicate combineWithAnd(CriteriaBuilder cb, List<Predicate> predicates) {
      return predicates.isEmpty() ? null : cb.and(predicates.toArray(new Predicate[0]));
  }

  public static Predicate combineWithOr(CriteriaBuilder cb, List<Predicate> predicates) {
      return predicates.isEmpty() ? null : cb.or(predicates.toArray(new Predicate[0]));
  }
}
