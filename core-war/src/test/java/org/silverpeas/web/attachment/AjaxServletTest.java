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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.cache.service.CacheAccessorProvider;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.personalization.UserMenuDisplay;
import org.silverpeas.core.personalization.UserPreferences;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.SimpleDocumentAccessControl;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests on the actions the {@link AjaxServlet} performs on attachments: the user must have
 * the right to modify an attachment to lock it or to change its position among the other
 * attachments of the same contribution; being authenticated isn't enough.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class AjaxServletTest {

  private static final String USER_ID = "2021";
  private static final String COMPONENT_ID = "kmelia1";
  private static final String FIRST_DOCUMENT_ID = "8f563cc4-2c1f-4e81-aeb7-1452e2381e16";
  private static final String SECOND_DOCUMENT_ID = "13822582-b144-42e9-8c1a-b48f5ea9aafb";
  private static final String LANGUAGE = "fr";

  @TestManagedMock
  private SimpleDocumentAccessControl documentAccessControl;
  @TestManagedMock
  private AttachmentService attachmentService;
  @TestedBean
  private AjaxServlet servlet;

  private HttpServletRequest request;
  private HttpServletResponse response;
  private StringWriter output;

  @BeforeEach
  void setUpTheRequestOfAUser() throws Exception {
    User user = mock(User.class);
    when(user.getId()).thenReturn(USER_ID);
    when(user.getUserPreferences()).thenReturn(
        new UserPreferences(USER_ID, LANGUAGE, ZoneId.of("Europe/Paris"), null, null, false,
            false, false, UserMenuDisplay.ALL));
    CacheAccessorProvider.getSessionCacheAccessor().newSessionCache(user);

    request = mock(HttpServletRequest.class);
    HttpSession session = mock(HttpSession.class);
    when(session.getAttribute("Silverpeas_Attachment_ComponentId")).thenReturn(COMPONENT_ID);
    when(request.getSession()).thenReturn(session);
    when(request.getSession(anyBoolean())).thenReturn(session);
    response = mock(HttpServletResponse.class);
    output = new StringWriter();
    when(response.getWriter()).thenReturn(new PrintWriter(output));
  }

  @Test
  void aUserNotAuthorizedToModifyADocumentCannotLockIt() throws IOException {
    SimpleDocument document = existingDocument(FIRST_DOCUMENT_ID);
    userIsAuthorizedToModify(document, false);
    askFor("Checkout", "Id", FIRST_DOCUMENT_ID, "FileLanguage", LANGUAGE);

    servlet.doPost(request, response);

    verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
    verify(attachmentService, never()).lock(anyString(), anyString(), anyString());
    assertThat(checkedOperations(), everyItem(is(Set.of(AccessControlOperation.MODIFICATION))));
  }

  @Test
  void aUserAuthorizedToModifyADocumentLocksIt() throws IOException {
    SimpleDocument document = existingDocument(FIRST_DOCUMENT_ID);
    when(document.getReservation()).thenReturn(new Date());
    userIsAuthorizedToModify(document, true);
    when(attachmentService.lock(FIRST_DOCUMENT_ID, USER_ID, LANGUAGE)).thenReturn(true);
    askFor("Checkout", "Id", FIRST_DOCUMENT_ID, "FileLanguage", LANGUAGE);

    servlet.doPost(request, response);

    verify(attachmentService).lock(FIRST_DOCUMENT_ID, USER_ID, LANGUAGE);
    verify(response, never()).sendError(anyInt());
    assertThat(output.toString(), not(is("nok")));
    assertThat(checkedOperations(), everyItem(is(Set.of(AccessControlOperation.MODIFICATION))));
  }

  @Test
  void anUnknownDocumentCannotBeLocked() throws IOException {
    askFor("Checkout", "Id", FIRST_DOCUMENT_ID, "FileLanguage", LANGUAGE);

    servlet.doPost(request, response);

    verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    verify(attachmentService, never()).lock(anyString(), anyString(), anyString());
  }

  @Test
  void aUserNotAuthorizedToModifyOneOfTheDocumentsCannotReorderThem() throws IOException {
    SimpleDocument first = existingDocument(FIRST_DOCUMENT_ID);
    SimpleDocument second = existingDocument(SECOND_DOCUMENT_ID);
    userIsAuthorizedToModify(first, true);
    userIsAuthorizedToModify(second, false);
    askFor("Sort", "orderedList", FIRST_DOCUMENT_ID + "," + SECOND_DOCUMENT_ID);

    servlet.doPost(request, response);

    verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
    verify(attachmentService, never()).reorderDocuments(anyList());
  }

  @Test
  void aUserAuthorizedToModifyAllTheDocumentsReordersThem() throws IOException {
    SimpleDocument first = existingDocument(FIRST_DOCUMENT_ID);
    SimpleDocument second = existingDocument(SECOND_DOCUMENT_ID);
    userIsAuthorizedToModify(first, true);
    userIsAuthorizedToModify(second, true);
    askFor("Sort", "orderedList", SECOND_DOCUMENT_ID + "," + FIRST_DOCUMENT_ID);

    servlet.doPost(request, response);

    verify(attachmentService).reorderDocuments(List.of(second, first));
    verify(response, never()).sendError(anyInt());
    assertThat(output.toString(), is("ok"));
    assertThat(checkedOperations(), everyItem(is(Set.of(AccessControlOperation.MODIFICATION))));
  }

  @Test
  void unknownDocumentsCannotBeReordered() throws IOException {
    SimpleDocument first = existingDocument(FIRST_DOCUMENT_ID);
    userIsAuthorizedToModify(first, true);
    askFor("Sort", "orderedList", FIRST_DOCUMENT_ID + "," + SECOND_DOCUMENT_ID);

    servlet.doPost(request, response);

    verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    verify(attachmentService, never()).reorderDocuments(anyList());
  }

  @Test
  void theUnlockingIsNoMoreSupported() throws IOException {
    SimpleDocument document = existingDocument(FIRST_DOCUMENT_ID);
    userIsAuthorizedToModify(document, true);
    askFor("Checkin", "Id", FIRST_DOCUMENT_ID, "FileLanguage", LANGUAGE, "force_release", "true");

    servlet.doPost(request, response);

    verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
    verify(attachmentService, never()).unlock(any());
  }

  @Test
  void theDeletionIsNoMoreSupported() throws IOException {
    SimpleDocument document = existingDocument(FIRST_DOCUMENT_ID);
    userIsAuthorizedToModify(document, true);
    askFor("Delete", "id", FIRST_DOCUMENT_ID, "languagesToDelete", "all");

    servlet.doPost(request, response);

    verify(response).sendError(HttpServletResponse.SC_BAD_REQUEST);
    verify(attachmentService, never()).deleteAttachment(any());
    verify(attachmentService, never()).removeContent(any(), anyString(), anyBoolean());
  }

  private void askFor(final String action, final String... parameters) {
    when(request.getParameter("Action")).thenReturn(action);
    for (int i = 0; i < parameters.length; i += 2) {
      when(request.getParameter(parameters[i])).thenReturn(parameters[i + 1]);
    }
  }

  private SimpleDocument existingDocument(final String id) {
    SimpleDocument document = mock(SimpleDocument.class);
    when(document.getId()).thenReturn(id);
    when(document.getInstanceId()).thenReturn(COMPONENT_ID);
    when(document.getPk()).thenReturn(new SimpleDocumentPK(id, COMPONENT_ID));
    when(attachmentService.searchDocumentById(argThatIsThePkOf(id), any())).thenReturn(document);
    return document;
  }

  private static SimpleDocumentPK argThatIsThePkOf(final String id) {
    return argThat(pk -> pk != null && id.equals(pk.getId()));
  }

  private void userIsAuthorizedToModify(final SimpleDocument document, final boolean authorized) {
    when(documentAccessControl.isUserAuthorized(eq(USER_ID), eq(document),
        any(AccessControlContext.class))).thenReturn(authorized);
  }

  private List<Set<AccessControlOperation>> checkedOperations() {
    ArgumentCaptor<AccessControlContext> context =
        ArgumentCaptor.forClass(AccessControlContext.class);
    verify(documentAccessControl, atLeastOnce()).isUserAuthorized(eq(USER_ID),
        any(SimpleDocument.class), context.capture());
    return context.getAllValues().stream()
        .map(AccessControlContext::getOperations)
        .collect(Collectors.toList());
  }
}
