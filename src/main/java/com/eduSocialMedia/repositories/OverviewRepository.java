package com.eduSocialMedia.repositories;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Repository;

import com.eduSocialMedia.enums.OverviewPartEnum;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;

/**
 * Counts rows that are not deleted.
 */
@Repository
public class OverviewRepository {
  private final EntityManager entityManager;

  OverviewRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  public long count(OverviewPartEnum part) {
    return ((Number) this.entityManager
        .createNativeQuery("select count(*) from " + part.getTable() + " where is_deleted is not true")
        .getSingleResult()).longValue();
  }

  /**
   * How many were created on each day of the zone, from that day on. Days without any are missing.
   */
  @SuppressWarnings("unchecked")
  public Map<LocalDate, Long> countByDay(OverviewPartEnum part, LocalDate from, ZoneId zone) {
    // created_at is written in the time zone of the server, which may be another one
    ZoneId serverZone = ZoneId.systemDefault();
    LocalDateTime start = from.atStartOfDay(zone).withZoneSameInstant(serverZone).toLocalDateTime();
    List<Tuple> rows = this.entityManager.createNativeQuery("select cast(created_at at time zone :serverZone"
        + " at time zone :zone as date) as created_day, count(*) as total from " + part.getTable()
        + " where is_deleted is not true and created_at >= :start group by 1", Tuple.class)
        .setParameter("serverZone", serverZone.getId())
        .setParameter("zone", zone.getId())
        .setParameter("start", start)
        .getResultList();
    return rows.stream().collect(Collectors.toMap(row -> row.get("created_day", LocalDate.class),
        row -> row.get("total", Number.class).longValue()));
  }
}
