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

import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * The contract of the integration tests on the update of a web resource: the common cases on the
 * authentication of the user, on an unexisting resource and on an invalid state of the resource
 * are checked by its default test methods.
 * @author mmoquillon
 */
public interface WebResourceUpdateTest {

  WebClient webClient();

  /**
   * @return the URI of the resource to update, relative to the root of the web services.
   */
  String aResourceURI();

  /**
   * @return the URI of a resource that doesn't exist, relative to the root of the web services.
   */
  String anUnexistingResourceURI();

  /**
   * @return the resource to update, as sent to the web service.
   */
  Object aResource();

  /**
   * @return the API token of the user that updates the resource.
   */
  String apiToken();

  default Response putAt(String uri, Object entity) {
    return putAt(uri, entity, Authentication.apiToken(apiToken()));
  }

  default Response putAt(String uri, Object entity, Authentication authentication) {
    return webClient().request(uri, MediaType.APPLICATION_JSON_TYPE, authentication)
        .put(Entity.entity(entity, MediaType.APPLICATION_JSON_TYPE));
  }

  @Test
  default void updateOfAResourceByANonAuthenticatedUser() {
    try (Response response = putAt(aResourceURI(), aResource(), Authentication.NONE)) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void updateOfAResourceWithAnUnknownToken() {
    try (Response response = putAt(aResourceURI(), aResource(),
        Authentication.apiToken(UUID.randomUUID().toString()))) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void updateOfAnUnexistingResource() {
    try (Response response = putAt(anUnexistingResourceURI(), aResource())) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }

  @Test
  default void updateWithAnInvalidResourceState() {
    try (Response response = putAt(aResourceURI(),
        "{\"uri\": \"https://toto.chez-les-papoos.com/invalid/resource\"}")) {
      assertThat(response.getStatus(), is(Response.Status.BAD_REQUEST.getStatusCode()));
    }
  }
}
