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
package org.silverpeas.core.comment.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.comment.model.Comment;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests on the deletion of all comments belonging to a component instance.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData("comment-dataset.sql")
class ComponentInstanceDeletionIT {

  private static final String COMPONENT_INSTANCE_ID = "instanceId10";

  private DefaultCommentService service;

  @BeforeEach
  void getTheService() {
    service = ServiceProvider.getService(DefaultCommentService.class);
  }

  @Test
  void allCommentsShouldBeDeletedWithAnExistingComponentInstance() {
    List<Comment> commentsToDelete = getAllCommentsFor(COMPONENT_INSTANCE_ID);
    List<Comment> otherComments = getAllCommentsFor("instanceId20");
    assertFalse(commentsToDelete.isEmpty());
    assertFalse(otherComments.isEmpty());

    service.delete(COMPONENT_INSTANCE_ID);

    assertTrue(getAllCommentsFor(COMPONENT_INSTANCE_ID).isEmpty());
    assertEquals(otherComments.size(), getAllCommentsFor("instanceId20").size());
  }

  @Test
  void nothingIsDoneForANonExistingComponentInstance() {
    int commentsCount = getAllCommentsFor(COMPONENT_INSTANCE_ID).size();
    int otherCommentsCount = getAllCommentsFor("instanceId20").size();
    assertTrue(getAllCommentsFor("toto").isEmpty());

    service.delete("toto");

    assertEquals(commentsCount, getAllCommentsFor(COMPONENT_INSTANCE_ID).size());
    assertEquals(otherCommentsCount, getAllCommentsFor("instanceId20").size());
  }

  private List<Comment> getAllCommentsFor(String instanceId) {
    return service.getAllCommentsOnResource(null, new ResourceReference(null, instanceId));
  }
}
