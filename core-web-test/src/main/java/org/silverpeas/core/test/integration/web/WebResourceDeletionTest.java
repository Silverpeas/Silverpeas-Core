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
 * The contract of the integration tests on the deletion of a web resource: the common cases on
 * the authentication of the user and on an unexisting resource are checked by its default test
 * methods.
 * @author mmoquillon
 */
public interface WebResourceDeletionTest {

  WebClient webClient();

  /**
   * @return the URI of the resource to delete, relative to the root of the web services.
   */
  String aResourceURI();

  /**
   * @return the URI of a resource that doesn't exist, relative to the root of the web services.
   */
  String anUnexistingResourceURI();

  /**
   * @return the API token of the user that deletes the resource.
   */
  String apiToken();

  default Response deleteAt(String uri) {
    return deleteAt(uri, Authentication.apiToken(apiToken()));
  }

  default Response deleteAt(String uri, Authentication authentication) {
    return webClient().request(uri, MediaType.APPLICATION_JSON_TYPE, authentication).delete();
  }

  @Test
  default void deletionOfAResourceByANonAuthenticatedUser() {
    try (Response response = deleteAt(aResourceURI(), Authentication.NONE)) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void deletionOfAResourceWithAnUnknownToken() {
    try (Response response = deleteAt(aResourceURI(),
        Authentication.apiToken(UUID.randomUUID().toString()))) {
      assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
    }
  }

  @Test
  default void deletionOfAnUnexistingResource() {
    try (Response response = deleteAt(anUnexistingResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.NOT_FOUND.getStatusCode()));
    }
  }
}
