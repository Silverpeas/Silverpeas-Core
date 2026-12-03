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

package org.silverpeas.web.attachment;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.SimpleDocumentAccessControl;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests on the rights with which the attachment pane of a contribution is displayed to a
 * user: the profile asked by the application is lowered to the one of a simple user when the user
 * cannot add documents to the contribution, and only the documents the user can access are
 * displayed.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class AttachmentPaneRightsTest {

  private static final String USER_ID = "2021";
  private static final String COMPONENT_ID = "kmelia1";
  private static final String PUBLICATION_ID = "4";
  private static final ResourceReference PUBLICATION =
      new ResourceReference(PUBLICATION_ID, COMPONENT_ID);

  @TestManagedMock
  private SimpleDocumentAccessControl documentAccessControl;
  @TestedBean
  private AttachmentPaneRights rights;

  @Test
  void theProfileAskedForAUserAuthorizedToAddDocumentsIsKept() {
    userIsAuthorized(true);

    String profile = rights.getProfile(USER_ID, PUBLICATION, "admin");

    assertThat(profile, is("admin"));
    assertThat(checkedOperations(), contains(AccessControlOperation.CREATION));
  }

  @Test
  void theProfileAskedForAUserNotAuthorizedToAddDocumentsIsTheOneOfASimpleUser() {
    userIsAuthorized(false);

    String profile = rights.getProfile(USER_ID, PUBLICATION, "admin");

    assertThat(profile, is("user"));
  }

  @Test
  void theAuthorizationToAddDocumentsIsCheckedOnTheContribution() {
    userIsAuthorized(true);

    rights.getProfile(USER_ID, PUBLICATION, "writer");

    ArgumentCaptor<SimpleDocument> document = ArgumentCaptor.forClass(SimpleDocument.class);
    verify(documentAccessControl).isUserAuthorized(eq(USER_ID), document.capture(),
        any(AccessControlContext.class));
    assertThat(document.getValue().getForeignId(), is(PUBLICATION_ID));
    assertThat(document.getValue().getInstanceId(), is(COMPONENT_ID));
  }

  @Test
  void aDocumentTheUserCanAccessIsDisplayed() {
    SimpleDocument document = mock(SimpleDocument.class);
    when(documentAccessControl.isUserAuthorized(eq(USER_ID), eq(document),
        any(AccessControlContext.class))).thenReturn(true);

    assertThat(rights.canBeDisplayed(USER_ID, document), is(true));
    assertThat(AccessControlOperation.isPersistActionFrom(checkedOperations()), is(false));
  }

  @Test
  void aDocumentTheUserCannotAccessIsNotDisplayed() {
    SimpleDocument document = mock(SimpleDocument.class);
    when(documentAccessControl.isUserAuthorized(eq(USER_ID), eq(document),
        any(AccessControlContext.class))).thenReturn(false);

    assertThat(rights.canBeDisplayed(USER_ID, document), is(false));
  }

  private void userIsAuthorized(final boolean authorized) {
    when(documentAccessControl.isUserAuthorized(eq(USER_ID), any(SimpleDocument.class),
        any(AccessControlContext.class))).thenReturn(authorized);
  }

  private Set<AccessControlOperation> checkedOperations() {
    ArgumentCaptor<AccessControlContext> context =
        ArgumentCaptor.forClass(AccessControlContext.class);
    verify(documentAccessControl).isUserAuthorized(eq(USER_ID), any(SimpleDocument.class),
        context.capture());
    return context.getValue().getOperations();
  }
}
