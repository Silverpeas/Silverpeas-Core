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
package org.silverpeas.core.workflow.engine.user;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.date.Period;
import org.silverpeas.core.persistence.datasource.OperationContext;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.SQLRequester;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.workflow.api.WorkflowException;
import org.silverpeas.core.workflow.api.user.Replacement;
import org.silverpeas.core.workflow.api.user.ReplacementList;
import org.silverpeas.core.workflow.api.user.User;
import org.silverpeas.core.workflow.engine.WorkflowHub;
import org.silverpeas.kernel.SilverpeasRuntimeException;

import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests on the persistence of the replacements of users in the workflows.
 */
@IntegrationTest
@ModifiesData("replacement-dataset.sql")
class ReplacementIT {

  private static final String WORKFLOW_INSTANCE_ID = "workflow1042";
  private static final String REPLACEMENT_ID = "c550ffb1-6e76-4947-9fe3-b69777d758b6";
  private static final String ADMIN = "0";
  private static final String HETFIELD = "2";
  private static final String HAMMETT = "3";
  private static final String HOMER = "4";

  @Test
  void getNoReplacementsOfAUserWithoutAnyReplacements() {
    assertTrue(Replacement.getAllOf(aUser(ADMIN), WORKFLOW_INSTANCE_ID).isEmpty());
  }

  @Test
  void getNoReplacementsByAUserWithoutAnyReplacements() {
    assertTrue(Replacement.getAllBy(aUser(ADMIN), WORKFLOW_INSTANCE_ID).isEmpty());
  }

  @Test
  void saveNewReplacementBetweenTwoUsersShouldPersistAllItsData() throws SQLException {
    final LocalDate tomorrow = LocalDate.now().plusDays(1);
    OperationContext.fromUser(ADMIN);
    Replacement<?> saved = Replacement.between(aUser(HETFIELD), aUser(ADMIN))
        .inWorkflow(WORKFLOW_INSTANCE_ID)
        .during(Period.between(tomorrow, tomorrow.plusWeeks(2)))
        .save();
    assertTrue(saved.isPersisted());
    assertPersisted(saved);
  }

  @Test
  void updateAReplacement() throws SQLException {
    OperationContext.fromUser(ADMIN);
    final Replacement<?> replacement = Replacement.get(REPLACEMENT_ID)
        .orElseThrow(() -> new AssertionError("No replacement of id " + REPLACEMENT_ID));
    final Replacement<?> updated = replacement.setSubstitute(aUser(HOMER))
        .setPeriod(Period.between(LocalDate.now().plusDays(1), LocalDate.now().plusMonths(1)))
        .save();
    assertPersisted(updated);
  }

  @Test
  void getReplacementsOfAReplacedUserShouldReturnAllOfThem() {
    final User incumbent = aUser(HETFIELD);
    ReplacementList<?> replacements = Replacement.getAllOf(incumbent, WORKFLOW_INSTANCE_ID);
    assertEquals(2, replacements.size());
    assertTrue(replacements.stream()
        .allMatch(r -> r.getIncumbent().getUserId().equals(incumbent.getUserId())));
  }

  @Test
  void getReplacementsByASubstituteShouldReturnAllOfThem() {
    final User substitute = aUser(HAMMETT);
    ReplacementList<?> replacements = Replacement.getAllBy(substitute, WORKFLOW_INSTANCE_ID);
    assertEquals(2, replacements.size());
    assertTrue(replacements.stream()
        .allMatch(r -> r.getSubstitute().getUserId().equals(substitute.getUserId())));
  }

  @Test
  void getAllReplacementsInAWorkflowInstanceShouldReturnAllOfThem() {
    ReplacementList<?> replacements = Replacement.getAll(WORKFLOW_INSTANCE_ID);
    assertEquals(4, replacements.size());
    assertTrue(replacements.stream()
        .allMatch(r -> r.getWorkflowInstanceId().equals(WORKFLOW_INSTANCE_ID)));
  }

  @Test
  void getAllReplacementsWithGivenUsersInAWorkflowInstanceShouldReturnAllOfThem() {
    final User incumbent = aUser(HETFIELD);
    final User substitute = aUser(HAMMETT);
    ReplacementList<?> replacements =
        Replacement.getAllWith(incumbent, substitute, WORKFLOW_INSTANCE_ID);
    assertEquals(1, replacements.size());
    assertTrue(replacements.stream()
        .allMatch(r -> r.getWorkflowInstanceId().equals(WORKFLOW_INSTANCE_ID) &&
            r.getSubstitute().getUserId().equals(substitute.getUserId()) &&
            r.getIncumbent().getUserId().equals(incumbent.getUserId())));
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  @Test
  void getAReplacementByItsId() {
    Optional<Replacement> replacement = Replacement.get(REPLACEMENT_ID);
    assertTrue(replacement.isPresent());
    Replacement<?> r = replacement.get();
    assertEquals(REPLACEMENT_ID, r.getId());
    assertEquals(WORKFLOW_INSTANCE_ID, r.getWorkflowInstanceId());
    assertEquals(HETFIELD, r.getIncumbent().getUserId());
    assertEquals(HAMMETT, r.getSubstitute().getUserId());
    assertEquals(LocalDate.parse("2018-04-09"), r.getPeriod().getStartDate());
    assertEquals(LocalDate.parse("2018-04-13"), r.getPeriod().getEndDate());
  }

  private static void assertPersisted(Replacement<?> expected) throws SQLException {
    Map<String, Object> actual =
        SQLRequester.findOne("select * from sb_workflow_replacements where id = ?",
            expected.getId());
    assertFalse(actual.isEmpty());
    assertEquals(expected.getIncumbent().getUserId(), actual.get("INCUMBENTID"));
    assertEquals(expected.getSubstitute().getUserId(), actual.get("SUBSTITUTEID"));
    assertEquals(expected.getWorkflowInstanceId(), actual.get("WORKFLOWID"));
    assertEquals(expected.getPeriod().getStartDate(), toLocalDate(actual.get("STARTDATE")));
    assertEquals(expected.getPeriod().getEndDate(), toLocalDate(actual.get("ENDDATE")));
  }

  private static User aUser(final String userId) {
    try {
      return WorkflowHub.getUserManager().getUser(userId);
    } catch (WorkflowException e) {
      throw new SilverpeasRuntimeException(e);
    }
  }

  private static LocalDate toLocalDate(final Object date) {
    if (date instanceof Date sqlDate) {
      return sqlDate.toLocalDate();
    }
    throw new IllegalArgumentException("Not a Date");
  }
}
