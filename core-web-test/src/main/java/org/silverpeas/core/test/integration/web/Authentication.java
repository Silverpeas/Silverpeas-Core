/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.silverpeas.core.test.integration.web;

import jakarta.ws.rs.client.Invocation;
import org.silverpeas.kernel.util.StringUtil;

import java.nio.charset.StandardCharsets;

/**
 * The way a user is identified in a request to a REST web service of Silverpeas.
 *
 * @author mmoquillon
 */
public sealed interface Authentication {

  /**
   * No identification at all: the request is anonymous.
   */
  Authentication NONE = new None();

  /**
   * The user is identified by its API token.
   *
   * @param token the API token of the user.
   * @return the identification of the user by its token.
   */
  static Authentication apiToken(String token) {
    return new ApiToken(token);
  }

  /**
   * The user is authenticated by its credentials.
   *
   * @param login the login of the user.
   * @param domainId the identifier of the domain of the user.
   * @param password the password of the user.
   * @return the authentication of the user with its credentials.
   */
  static Authentication basic(String login, String domainId, String password) {
    return new Basic(login + "@domain" + domainId, password);
  }

  /**
   * The user is identified by the key of a session it has already opened.
   *
   * @param sessionKey the key of the session of the user.
   * @return the identification of the user by its session.
   */
  static Authentication session(String sessionKey) {
    return new Session(sessionKey);
  }

  /**
   * Sets this identification into the given request.
   *
   * @param request the request to a web service.
   * @return the request with the identification of the user.
   */
  Invocation.Builder setInto(Invocation.Builder request);

  record None() implements Authentication {
    @Override
    public Invocation.Builder setInto(Invocation.Builder request) {
      return request;
    }
  }

  record ApiToken(String token) implements Authentication {
    @Override
    public Invocation.Builder setInto(Invocation.Builder request) {
      return request.header("Authorization", "Bearer " + token);
    }
  }

  record Basic(String id, String password) implements Authentication {
    @Override
    public Invocation.Builder setInto(Invocation.Builder request) {
      String credentials = StringUtil.asBase64((id + ":" + password).getBytes(
          StandardCharsets.UTF_8));
      return request.header("Authorization", "Basic " + credentials);
    }
  }

  record Session(String key) implements Authentication {
    @Override
    public Invocation.Builder setInto(Invocation.Builder request) {
      return request.header("X-Silverpeas-Session", key);
    }
  }
}
