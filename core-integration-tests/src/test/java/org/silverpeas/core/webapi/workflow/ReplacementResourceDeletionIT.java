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
package org.silverpeas.core.webapi.workflow;

import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceDeletionTest;
import org.silverpeas.core.workflow.api.user.Replacement;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.webapi.workflow.ReplacementResources.*;

/**
 * Integration tests on the deletion of a replacement in a workflow instance by the
 * {@link ReplacementResource} web service: the replacement of Hammett by Hetfield in the workflow
 * instance workflow1042.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class ReplacementResourceDeletionIT implements WebResourceDeletionTest {

  private static final String REPLACEMENT_ID = "dfbd67fa-6ee7-477f-ab52-8d973d3c8c60";

  @RegisterExtension
  final WebClient webClient = new WebClient();

  private String requester = HAMMETT;

  @Test
  void theIncumbentDeletesOneOfHisReplacement() {
    assertTheReplacementIsDeleted();
  }

  @Test
  void theSubstituteDeletesOneOfTheReplacement() {
    requester = HETFIELD;
    assertTheReplacementIsDeleted();
  }

  @Test
  void theSupervisorDeletesAReplacement() {
    requester = MARGE;
    assertTheReplacementIsDeleted();
  }

  @Test
  void aNonConcernedUserDeletesAReplacement() {
    requester = HOMER;
    try (Response response = deleteAt(aResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.FORBIDDEN.getStatusCode()));
    }
    assertThat(Replacement.get(REPLACEMENT_ID).isPresent(), is(true));
  }

  private void assertTheReplacementIsDeleted() {
    try (Response response = deleteAt(aResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.NO_CONTENT.getStatusCode()));
    }
    assertThat(Replacement.get(REPLACEMENT_ID).isPresent(), is(false));
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return replacementUri(WORKFLOW_1042, REPLACEMENT_ID);
  }

  @Override
  public String anUnexistingResourceURI() {
    return replacementUri(WORKFLOW_1024, REPLACEMENT_ID);
  }

  @Override
  public String apiToken() {
    return apiTokenOf(requester);
  }
}
