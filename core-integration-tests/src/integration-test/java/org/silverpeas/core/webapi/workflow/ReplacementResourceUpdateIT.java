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
import org.apache.commons.lang3.reflect.FieldUtils;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.integration.notification.NotificationRecorder;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceUpdateTest;
import org.silverpeas.core.webapi.util.UserEntity;
import org.silverpeas.core.workflow.api.UserManager;
import org.silverpeas.core.workflow.api.WorkflowException;
import org.silverpeas.core.workflow.api.user.Replacement;

import java.net.URI;
import java.time.LocalDate;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.webapi.workflow.ReplacementResources.*;

/**
 * Integration tests on the update of a replacement in a workflow instance by the
 * {@link ReplacementResource} web service: the replacement of Homer by Hetfield in the workflow
 * instance workflow1024. The notifications of the update to the concerned users are recorded
 * instead of being delivered, so that their asynchronous delivery doesn't outlive the test.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class ReplacementResourceUpdateIT implements WebResourceUpdateTest {

  private static final String REPLACEMENT_ID = "92b0fa2f-3287-4f99-a9b7-16424f82d607";
  private static final String REPLACEMENT_IN_ANOTHER_WORKFLOW_ID =
      "dfbd67fa-6ee7-477f-ab52-8d973d3c8c60";

  @RegisterExtension
  final WebClient webClient = new WebClient();
  @RegisterExtension
  final NotificationRecorder notifications = new NotificationRecorder();

  @Inject
  private UserManager userManager;

  private String requester = HOMER;

  @Test
  void aUserChangesTheSubstituteInAReplacementOfHim() throws WorkflowException {
    assertTheSubstituteIsChanged();
  }

  @Test
  void aUserChangesThePeriodInAReplacementOfHim() {
    assertThePeriodIsChanged();
  }

  @Test
  @Disabled("""
      Defect: ReplacementRepository.save reads the replacement before its update with
      Transaction.performInNew, which returns the instance being updated instead of its persisted
      state; the notifier then sees no change and notifies nobody.""")
  void aChangeOfThePeriodIsNotifiedToTheSubstitute() {
    assertThePeriodIsChanged();
    assertTheUsersAreNotified(notifications, HETFIELD);
  }

  @Test
  void aSupervisorChangesTheSubstituteInAReplacementOfAUser() throws WorkflowException {
    requester = MARGE;
    assertTheSubstituteIsChanged();
  }

  @Test
  void aSupervisorChangesThePeriodOfAReplacementOfAUser() {
    requester = MARGE;
    assertThePeriodIsChanged();
  }

  @Test
  void aUserUpdateAReplacementForHim() throws WorkflowException {
    requester = HAMMETT;
    final ReplacementEntity expected = aResource();
    expected.setSubstitute(userManager.getUser(HAMMETT));
    assertTheUpdateFailsWith(expected, Response.Status.FORBIDDEN);
  }

  @Test
  void aSubstituteUpdateAReplacement() {
    requester = HETFIELD;
    final ReplacementEntity expected = aResource();
    expected.setStartDate(LocalDate.now().plusDays(1));
    expected.setEndDate(LocalDate.now().plusMonths(1));
    assertTheUpdateFailsWith(expected, Response.Status.FORBIDDEN);
  }

  @Test
  void aSubstituteUpdateAReplacementForHim() throws IllegalAccessException {
    requester = HETFIELD;
    final ReplacementEntity expected = aResource();
    FieldUtils.writeField(expected, "incumbent", new UserEntity(User.getById(HETFIELD)), true);
    assertTheUpdateFailsWith(expected, Response.Status.BAD_REQUEST);
  }

  @Test
  void updateOfAResourceFromAnInvalidOne() {
    final ReplacementEntity invalid = new ReplacementEntity(
        Replacement.get(REPLACEMENT_IN_ANOTHER_WORKFLOW_ID).orElseThrow());
    assertTheUpdateFailsWith(invalid, Response.Status.BAD_REQUEST);
  }

  private void assertTheSubstituteIsChanged() throws WorkflowException {
    final ReplacementEntity expected = aResource();
    expected.setSubstitute(userManager.getUser(HAMMETT));
    assertTheUpdateIsDone(expected);
  }

  private void assertThePeriodIsChanged() {
    final ReplacementEntity expected = aResource();
    expected.setStartDate(LocalDate.now().plusDays(1));
    expected.setEndDate(LocalDate.now().plusMonths(1));
    assertTheUpdateIsDone(expected);
  }

  private void assertTheUpdateIsDone(final ReplacementEntity expected) {
    try (Response response = putAt(aResourceURI(), expected)) {
      assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
      ReplacementEntity actual = response.readEntity(ReplacementEntity.class);
      assertThat(actual.getURI().toString(), endsWith("/services/" + aResourceURI()));
      assertThat(actual.getIncumbent().getId(), is(expected.getIncumbent().getId()));
      assertThat(actual.getSubstitute().getId(), is(expected.getSubstitute().getId()));
      assertThat(actual.getWorkflowInstanceId(), is(expected.getWorkflowInstanceId()));
      assertThat(actual.getStartDate(), is(expected.getStartDate()));
      assertThat(actual.getEndDate(), is(expected.getEndDate()));
    }
  }

  private void assertTheUpdateFailsWith(final ReplacementEntity entity,
      final Response.Status status) {
    try (Response response = putAt(aResourceURI(), entity)) {
      assertThat(response.getStatus(), is(status.getStatusCode()));
    }
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return replacementUri(WORKFLOW_1024, REPLACEMENT_ID);
  }

  @Override
  public String anUnexistingResourceURI() {
    return replacementUri(UNKNOWN_WORKFLOW, REPLACEMENT_ID);
  }

  @Override
  public ReplacementEntity aResource() {
    final String uri = "http://localhost:8080/silverpeas/services/" + aResourceURI();
    return ReplacementEntity.asWebEntity(Replacement.get(REPLACEMENT_ID).orElseThrow(),
        URI.create(uri));
  }

  @Override
  public String apiToken() {
    return apiTokenOf(requester);
  }
}
