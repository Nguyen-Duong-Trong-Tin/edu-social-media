package com.eduSocialMedia.utils;

import java.beans.PropertyDescriptor;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;

/**
 * The fields an update is about to change. It holds names only, so no value can end up in the audit log.
 *
 * @param fields names, as in the update DTO
 * @param isActive the new value when the update shows or hides the target, otherwise null
 */
public record AuditChanges(List<String> fields, Boolean isActive) {
  private static final String IS_ACTIVE = "isActive";

  /**
   * Call it before copying the DTO to the entity. Null fields of the DTO are ignored, like the converters do, and
   * "groupId" is compared with the id of "group".
   */
  public static AuditChanges between(Object updateDto, Object entity) {
    BeanWrapper dto = PropertyAccessorFactory.forBeanPropertyAccess(updateDto);
    BeanWrapper current = PropertyAccessorFactory.forBeanPropertyAccess(entity);
    List<String> fields = Stream.of(dto.getPropertyDescriptors()).map(PropertyDescriptor::getName)
        .filter(name -> !name.equals("class") && dto.getPropertyValue(name) != null
            && !Objects.equals(dto.getPropertyValue(name), valueOf(current, name)))
        .toList();
    return new AuditChanges(fields, fields.contains(IS_ACTIVE) ? (Boolean) dto.getPropertyValue(IS_ACTIVE) : null);
  }

  public boolean isEmpty() {
    return this.fields.isEmpty();
  }

  public boolean isOnlyVisibility() {
    return this.isActive != null && this.fields.size() == 1;
  }

  private static Object valueOf(BeanWrapper entity, String field) {
    if (!field.endsWith("Id")) {
      return entity.getPropertyValue(field);
    }
    String relation = field.substring(0, field.length() - 2);
    return entity.getPropertyValue(relation) == null ? null : entity.getPropertyValue(relation + ".id");
  }
}
