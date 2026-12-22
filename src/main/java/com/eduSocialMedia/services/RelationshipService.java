package com.eduSocialMedia.services;

import java.util.Collection;
import java.util.List;

import com.eduSocialMedia.dtos.friends.RelationshipResponseDto;

/**
 * Describes what other users are to me, for the friend buttons.
 */
public interface RelationshipService {
  /**
   * The caller must have checked that other exists and did not block me.
   */
  RelationshipResponseDto get(Long me, Long other);

  /**
   * In the order of others, with a fixed number of queries. Leaves out users who are missing, inactive, or blocked in
   * either direction.
   */
  List<RelationshipResponseDto> getAll(Long me, Collection<Long> others);
}
