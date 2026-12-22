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

import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.Invocation;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.UriBuilder;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.silverpeas.core.test.integration.TestExecution;

import java.net.URI;

/**
 * Extension providing a client of the REST web services of Silverpeas deployed with the
 * integration tests suite. A client is opened before each test and closed after it.
 * <p>
 * The URI of a web resource is relative to the root of the REST web services; it can carry a
 * query.
 * </p>
 *
 * @author mmoquillon
 */
public class WebClient implements BeforeEachCallback, AfterEachCallback {

  /**
   * The root of the REST web services in the archive deployed for the integration tests suite.
   */
  private static final URI SERVICES_ROOT =
      URI.create("http://localhost:8080/silverpeas-integration-tests/services/");

  private Client client;

  @Override
  public void beforeEach(ExtensionContext context) {
    if (TestExecution.isInContainer(context)) {
      client = ClientBuilder.newClient();
    }
  }

  @Override
  public void afterEach(ExtensionContext context) {
    if (client != null) {
      client.close();
      client = null;
    }
  }

  /**
   * Prepares a request to the given web resource.
   *
   * @param uri the URI of the web resource, relative to the root of the REST web services.
   * @param mediaType the media type of the expected response.
   * @param authentication the identification of the user sending the request.
   * @return a builder of the request.
   */
  public Invocation.Builder request(String uri, MediaType mediaType,
      Authentication authentication) {
    URI resource = UriBuilder.fromUri(SERVICES_ROOT.resolve(uri)).build();
    WebTarget target = client.target(resource);
    return authentication.setInto(target.request(mediaType));
  }
}
