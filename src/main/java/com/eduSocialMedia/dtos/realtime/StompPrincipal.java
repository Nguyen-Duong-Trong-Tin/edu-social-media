package com.eduSocialMedia.dtos.realtime;

import java.security.Principal;

/**
 * The user of a STOMP connection. The name is the user id: "/user/..." messages are addressed with it.
 */
public record StompPrincipal(String name) implements Principal {
  @Override
  public String getName() {
    return this.name;
  }
}
