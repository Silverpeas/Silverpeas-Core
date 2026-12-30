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

import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.date.Period;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.integration.notification.NotificationRecorder;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceCreationTest;
import org.silverpeas.core.workflow.api.UserManager;
import org.silverpeas.core.workflow.api.WorkflowException;
import org.silverpeas.core.workflow.api.user.Replacement;

import java.time.LocalDate;
import java.util.regex.Pattern;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.silverpeas.core.webapi.workflow.ReplacementResources.*;

/**
 * Integration tests on the creation of a replacement in a workflow instance by the
 * {@link ReplacementResource} web service: the replacement of Hetfield by Hammett in the workflow
 * instance workflow1024. The notifications of the created replacement to the concerned users are
 * recorded instead of being delivered.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class ReplacementResourceCreationIT implements WebResourceCreationTest {

  private static final Pattern CREATED_URI = Pattern.compile(
      "^http://localhost:8080/[a-z\\-]+/services/" + replacementsUri(WORKFLOW_1024) +
          "/[a-z0-9\\-]+$");

  @RegisterExtension
  final WebClient webClient = new WebClient();
  @RegisterExtension
  final NotificationRecorder notifications = new NotificationRecorder();

  @Inject
  private UserManager userManager;

  private String requester = HETFIELD;
  private ReplacementEntity resource;

  @BeforeEach
  void prepareAReplacement() throws WorkflowException {
    Period period = Period.between(LocalDate.now().plusDays(1), LocalDate.now().plusWeeks(3));
    Replacement<?> replacement =
        Replacement.between(userManager.getUser(HETFIELD), userManager.getUser(HAMMETT))
            .inWorkflow(WORKFLOW_1024)
            .during(period);
    resource = new ReplacementEntity(replacement);
  }

  @Test
  void aUserCreateANewReplacementOfHim() {
    assertTheReplacementIsCreated();
    assertTheUsersAreNotified(notifications, HAMMETT);
  }

  @Test
  void aSupervisorCreateANewReplacementOfAUser() {
    requester = MARGE;
    assertTheReplacementIsCreated();
    assertTheUsersAreNotified(notifications, HETFIELD, HAMMETT);
  }

  @Test
  void aUserCreateANewReplacementForHim() {
    requester = HAMMETT;
    try (Response response = post(aResource(), aResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.FORBIDDEN.getStatusCode()));
    }
  }

  private void assertTheReplacementIsCreated() {
    final ReplacementEntity expected = aResource();
    try (Response response = post(expected, aResourceURI())) {
      assertThat(response.getStatus(), is(Response.Status.CREATED.getStatusCode()));
      ReplacementEntity created = response.readEntity(ReplacementEntity.class);
      assertThat(created, notNullValue());
      assertThat(created.getURI(), is(response.getLocation()));
      assertThat(CREATED_URI.matcher(created.getURI().toString()).matches(), is(true));
      assertThat(created.getIncumbent().getId(), is(expected.getIncumbent().getId()));
      assertThat(created.getSubstitute().getId(), is(expected.getSubstitute().getId()));
      assertThat(created.getWorkflowInstanceId(), is(expected.getWorkflowInstanceId()));
      assertThat(created.getStartDate(), is(expected.getStartDate()));
      assertThat(created.getEndDate(), is(expected.getEndDate()));
    }
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return replacementsUri(WORKFLOW_1024);
  }

  @Override
  public ReplacementEntity aResource() {
    return resource;
  }

  @Override
  public String apiToken() {
    return apiTokenOf(requester);
  }
}
