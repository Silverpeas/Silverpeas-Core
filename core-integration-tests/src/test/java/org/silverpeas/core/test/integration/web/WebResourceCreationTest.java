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
 * Contract of the integration tests on the creation of a web resource: the tests implementing it
 * inherit the checks shared by all the web resources. A check that doesn't apply to a resource
 * is overridden with its own expectations, or disabled with the reason.
 *
 * @author mmoquillon
 */
public interface WebResourceCreationTest {

  /**
   * @return the client of the web services, registered as an extension by the test.
   */
  WebClient webClient();

  /**
   * @return the URI at which a web resource is posted, relative to the root of the web services.
   */
  String aResourceURI();

  /**
   * @return a valid representation of a web resource to post.
   */
  Object aResource();

  /**
   * @return the API token of the user posting the web resources in the tests.
   */
  String apiToken();

  /**
   * Posts in JSON the given representation of a web resource for the user of the tests.
   */
  default Response post(Object entity, String uri) {
    return post(entity, uri, Authentication.apiToken(apiToken()));
  }

  /**
   * Posts in JSON the given representation of a web resource.
   */
  default Response post(Object entity, String uri, Authentication authentication) {
    return webClient().request(uri, MediaType.APPLICATION_JSON_TYPE, authentication)
        .post(Entity.entity(entity, MediaType.APPLICATION_JSON_TYPE));
  }

  @Test
  default void creationOfANewResourceByANonAuthenticatedUser() {
    try (Response response = post(aResource(), aResourceURI(), Authentication.NONE)) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void creationOfANewResourceWithAnUnknownToken() {
    try (Response response = post(aResource(), aResourceURI(),
        Authentication.apiToken(UUID.randomUUID().toString()))) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void postAnInvalidResourceState() {
    try (Response response = post("{\"uri\": \"https://toto.chez-les-papoos.com/invalid/resource\"}",
        aResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.BAD_REQUEST.getStatusCode()));
    }
  }
}
