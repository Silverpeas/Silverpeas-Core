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
package org.silverpeas.core.personalorganizer.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.personalorganizer.model.Attendee;
import org.silverpeas.core.personalorganizer.model.ToDoHeader;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test on the implementation of the ComponentInstanceDeletion interface.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("todo-dataset.sql")
class ComponentInstanceDeletionIT {

  private static final String COMPONENT_INSTANCE_ID = "kmelia1000";
  private static final String OTHER_COMPONENT_INSTANCE_ID = "kmelia1001";

  @Inject
  private DefaultCalendarService calendar;

  @Test
  void deleteAllToDosForAnExistingComponentInstance() {
    assertEquals(List.of("1001", "1002", "1003"), todoIdsOf(COMPONENT_INSTANCE_ID));
    assertEquals(2, attendeesOf(COMPONENT_INSTANCE_ID).size());

    calendar.delete(COMPONENT_INSTANCE_ID);

    assertTrue(todoIdsOf(COMPONENT_INSTANCE_ID).isEmpty());
    assertEquals(List.of("1004"), todoIdsOf(OTHER_COMPONENT_INSTANCE_ID));
    assertEquals(1, attendeesOf(OTHER_COMPONENT_INSTANCE_ID).size());
  }

  @Test
  void deleteAllToDosForANonExistingComponentInstance() {
    assertTrue(todoIdsOf("kmelia1002").isEmpty());

    calendar.delete("kmelia1002");

    assertEquals(List.of("1001", "1002", "1003"), todoIdsOf(COMPONENT_INSTANCE_ID));
    assertEquals(List.of("1004"), todoIdsOf(OTHER_COMPONENT_INSTANCE_ID));
  }

  private List<String> todoIdsOf(final String instanceId) {
    return calendar.getExternalTodos(null, instanceId, "").stream()
        .map(ToDoHeader::getId)
        .sorted()
        .toList();
  }

  private List<Attendee> attendeesOf(final String instanceId) {
    return calendar.getExternalTodos(null, instanceId, "").stream()
        .flatMap(todo -> calendar.getToDoAttendees(todo.getId()).stream())
        .toList();
  }
}
