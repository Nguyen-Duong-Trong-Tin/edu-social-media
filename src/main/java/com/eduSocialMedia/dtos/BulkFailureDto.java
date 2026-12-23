package com.eduSocialMedia.dtos;

/**
 * @param error a code, e.g. NOT_FOUND or ALREADY_LOCKED
 */
public record BulkFailureDto(Long id, String error) {
}
