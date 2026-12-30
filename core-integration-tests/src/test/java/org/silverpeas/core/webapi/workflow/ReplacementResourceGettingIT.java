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
import org.silverpeas.core.test.integration.web.WebResourceGettingTest;

import java.time.LocalDate;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.is;
import static org.silverpeas.core.webapi.workflow.ReplacementResources.*;

/**
 * Integration tests on the getting of the replacements in a workflow instance by the
 * {@link ReplacementResource} web service.
 */
@IntegrationTest
@ModifiesData(DATA_SET)
class ReplacementResourceGettingIT implements WebResourceGettingTest {

  private static final String A_REPLACEMENT_ID = "64c8e712-e48a-4c63-b768-a5385f30a1ae";

  @RegisterExtension
  final WebClient webClient = new WebClient();

  private String requester = HOMER;

  @Test
  void getAllReplacementsByAnAuthorizedUser() {
    assertTheReplacementOfHomerByHetfieldIn(
        getReplacements(withSubstitute(replacementsUri(WORKFLOW_1024), HETFIELD)), WORKFLOW_1024);
  }

  @Test
  void getAllReplacementsOfAnAuthorizedUser() {
    assertTheReplacementOfHomerByHetfieldIn(
        getReplacements(withIncumbent(replacementsUri(WORKFLOW_1024), HOMER)), WORKFLOW_1024);
  }

  @Test
  void getAllReplacementsWithConcernedUsers() {
    assertTheReplacementOfHomerByHetfieldIn(getReplacements(
        withSubstitute(withIncumbent(replacementsUri(WORKFLOW_1024), HOMER), HETFIELD)),
        WORKFLOW_1024);
  }

  @Test
  void aNonConcernedUserAsksForAllReplacementsByASubstitute() {
    requester = HAMMETT;
    assertThat(getReplacements(withSubstitute(replacementsUri(WORKFLOW_1024), HETFIELD)).length,
        is(0));
  }

  @Test
  void aNonConcernedUserAsksForAllReplacementsOfAnIncumbent() {
    requester = HAMMETT;
    assertThat(getReplacements(withIncumbent(replacementsUri(WORKFLOW_1024), HOMER)).length,
        is(0));
  }

  @Test
  void aSupervisorAsksForAllReplacementsByASubstitute() {
    requester = MARGE;
    assertTheReplacementOfHomerByHetfieldIn(
        getReplacements(withSubstitute(replacementsUri(WORKFLOW_1024), HETFIELD)), WORKFLOW_1024);
  }

  @Test
  void aSupervisorAsksForAllReplacementsOfAnIncumbent() {
    requester = MARGE;
    assertTheReplacementOfHomerByHetfieldIn(
        getReplacements(withIncumbent(replacementsUri(WORKFLOW_1024), HOMER)), WORKFLOW_1024);
  }

  @Test
  void aSupervisorAsksForAllReplacementsInAWorkflow() {
    requester = MARGE;
    ReplacementEntity[] replacements = getReplacements(replacementsUri(WORKFLOW_1042));
    assertThat(replacements.length, is(4));
    assertThat(Stream.of(replacements)
        .allMatch(r -> r.getWorkflowInstanceId().equals(WORKFLOW_1042)), is(true));
  }

  @Test
  void aNonSupervisorAsksForAllReplacementsInAWorkflow() {
    try (Response response = getAt(replacementsUri(WORKFLOW_1042), Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.FORBIDDEN.getStatusCode()));
    }
  }

  @Test
  void aSupervisorAsksForAGivenReplacement() {
    requester = MARGE;
    assertTheReplacementOfHomerByHammett(getReplacement());
  }

  @Test
  void anIncumbentAsksForOneOfHisReplacement() {
    requester = HOMER;
    assertTheReplacementOfHomerByHammett(getReplacement());
  }

  @Test
  void aSubstituteAsksForOneOfHisReplacement() {
    requester = HAMMETT;
    assertTheReplacementOfHomerByHammett(getReplacement());
  }

  @Test
  void aNonSupervisorAsksForAReplacementForWhichHeIsNotConcerned() {
    requester = HETFIELD;
    try (Response response = getAt(replacementUri(WORKFLOW_1042, A_REPLACEMENT_ID),
        Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.FORBIDDEN.getStatusCode()));
    }
  }

  private ReplacementEntity[] getReplacements(final String uri) {
    try (Response response = getAt(uri, Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
      return response.readEntity(ReplacementEntity[].class);
    }
  }

  private ReplacementEntity getReplacement() {
    final String uri = replacementUri(WORKFLOW_1042, A_REPLACEMENT_ID);
    try (Response response = getAt(uri, Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
      ReplacementEntity replacement = response.readEntity(ReplacementEntity.class);
      assertThat(replacement.getURI().toString(), endsWith(uri));
      return replacement;
    }
  }

  private static void assertTheReplacementOfHomerByHetfieldIn(
      final ReplacementEntity[] replacements, final String workflowId) {
    assertThat(replacements.length, is(1));
    assertThat(replacements[0].getURI().isAbsolute(), is(true));
    assertThat(replacements[0].getIncumbent().getId(), is(HOMER));
    assertThat(replacements[0].getSubstitute().getId(), is(HETFIELD));
    assertThat(replacements[0].getWorkflowInstanceId(), is(workflowId));
  }

  private static void assertTheReplacementOfHomerByHammett(final ReplacementEntity replacement) {
    assertThat(replacement.getIncumbent().getId(), is(HOMER));
    assertThat(replacement.getSubstitute().getId(), is(HAMMETT));
    assertThat(replacement.getWorkflowInstanceId(), is(WORKFLOW_1042));
    assertThat(replacement.getStartDate(), is(LocalDate.parse("2018-04-09")));
    assertThat(replacement.getEndDate(), is(LocalDate.parse("2018-04-13")));
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return withIncumbent(replacementsUri(WORKFLOW_1024), HOMER);
  }

  @Override
  public String anUnexistingResourceURI() {
    return withIncumbent(replacementsUri(UNKNOWN_WORKFLOW), HOMER);
  }

  @Override
  public String apiToken() {
    return apiTokenOf(requester);
  }
}
