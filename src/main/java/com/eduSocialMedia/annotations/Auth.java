package com.eduSocialMedia.annotations;

import com.eduSocialMedia.enums.AuthTypeEnum;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auth {
  AuthTypeEnum[] value() default {};

  /**
   * Permission codes (see PermissionCode) an ACCOUNT caller's role must all have.
   * USER callers have no permissions and are not checked against this list.
   */
  String[] permissions() default {};
}
