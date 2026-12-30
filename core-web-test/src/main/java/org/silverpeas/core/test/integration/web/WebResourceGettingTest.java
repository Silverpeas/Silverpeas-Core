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

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Contract of the integration tests on the getting of a web resource: the tests implementing it
 * inherit the checks shared by all the web resources. A check that doesn't apply to a resource
 * is overridden with its own expectations, or disabled with the reason.
 *
 * @author mmoquillon
 */
public interface WebResourceGettingTest {

  /**
   * @return the client of the web services, registered as an extension by the test.
   */
  WebClient webClient();

  /**
   * @return the URI of an existing web resource, relative to the root of the web services.
   */
  String aResourceURI();

  /**
   * @return the URI of a web resource that doesn't exist.
   */
  String anUnexistingResourceURI();

  /**
   * @return the API token of the user getting the web resources in the tests.
   */
  String apiToken();

  /**
   * Gets in JSON the representation of the given web resource for the user of the tests.
   */
  default <C> C getAt(String uri, Class<C> type) {
    return getAt(uri, MediaType.APPLICATION_JSON_TYPE, Authentication.apiToken(apiToken()), type);
  }

  /**
   * Gets the representation of the given web resource.
   */
  default <C> C getAt(String uri, MediaType mediaType, Authentication authentication,
      Class<C> type) {
    return webClient().request(uri, mediaType, authentication).get(type);
  }

  @Test
  default void gettingAResourceByANonAuthenticatedUser() {
    try (Response response = getAt(aResourceURI(), MediaType.APPLICATION_JSON_TYPE,
        Authentication.NONE, Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void gettingAResourceWithAnUnknownToken() {
    try (Response response = getAt(aResourceURI(), MediaType.APPLICATION_JSON_TYPE,
        Authentication.apiToken(UUID.randomUUID().toString()), Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void gettingAnUnexistingResource() {
    try (Response response = getAt(anUnexistingResourceURI(), Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }
}
