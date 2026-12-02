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
package org.silverpeas.core.webapi.attachment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.attachment.ActifyDocumentProcessor;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.importexport.versioning.DocumentVersion;
import org.silverpeas.core.personalization.UserMenuDisplay;
import org.silverpeas.core.personalization.UserPreferences;
import org.silverpeas.core.security.authorization.AccessControlContext;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.SimpleDocumentAccessControl;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.attachment.SimpleDocumentUploadData;
import org.silverpeas.core.web.http.HttpRequest;
import org.silverpeas.core.web.http.RequestFile;
import org.silverpeas.core.web.WebResourceUri;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;

import javax.ws.rs.WebApplicationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.Date;
import java.util.Optional;
import java.util.Set;

import static javax.ws.rs.core.Response.Status.FORBIDDEN;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests on the creation of a document attached to a contribution: the user must have the
 * right to create or to modify the documents of the contribution, otherwise nothing is saved.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class SimpleDocumentResourceCreatorTest {

  private static final String USER_ID = "2009";
  private static final String COMPONENT_ID = "kmelia6";
  private static final String PUBLICATION_ID = "12";
  private static final String FILENAME = "evil.txt";

  @TestManagedMock
  private SimpleDocumentAccessControl documentAccessController;
  @TestManagedMock
  private AttachmentService attachmentService;
  @TestManagedMock
  private ActifyDocumentProcessor actifyDocumentProcessor;
  @TestedBean
  private SimpleDocumentResourceCreator4Test resource;

  private SimpleDocumentUploadData uploadData;

  @BeforeEach
  void initUploadOfANewDocument() {
    uploadData = uploadDataOf(null);
  }

  @Test
  void aUserNotAuthorizedToCreateADocumentIsRejected() {
    userIsAuthorized(false);

    WebApplicationException e = assertThrows(WebApplicationException.class,
        () -> resource.createSimpleDocument(uploadData, FILENAME));

    assertThat(e.getResponse().getStatus(), is(FORBIDDEN.getStatusCode()));
    assertThat(checkedOperations(), contains(AccessControlOperation.CREATION));
    verify(attachmentService, never()).createAttachment(any(), any(InputStream.class),
        anyBoolean(), anyBoolean());
  }

  @Test
  void aUserNotAuthorizedToModifyAnExistingDocumentIsRejected() {
    uploadData = uploadDataOf(DocumentVersion.TYPE_PUBLIC_VERSION);
    SimpleDocument existingDocument = mock(SimpleDocument.class);
    when(attachmentService.findExistingDocument(any(), eq(FILENAME), any(), anyString()))
        .thenReturn(existingDocument);
    userIsAuthorized(false);

    WebApplicationException e = assertThrows(WebApplicationException.class,
        () -> resource.createSimpleDocument(uploadData, FILENAME));

    assertThat(e.getResponse().getStatus(), is(FORBIDDEN.getStatusCode()));
    assertThat(checkedOperations(), contains(AccessControlOperation.MODIFICATION));
    verify(attachmentService, never()).lock(anyString(), anyString(), anyString());
    verify(attachmentService, never()).updateAttachment(any(), any(InputStream.class),
        anyBoolean(), anyBoolean());
  }

  @Test
  void aUserAuthorizedToCreateADocumentCreatesIt() throws IOException {
    userIsAuthorized(true);
    SimpleDocument createdDocument = mock(SimpleDocument.class);
    when(createdDocument.getPk()).thenReturn(new SimpleDocumentPK("1", COMPONENT_ID));
    when(createdDocument.getCreationDate()).thenReturn(new Date());
    when(createdDocument.getLanguage()).thenReturn("fr");
    when(attachmentService.createAttachment(any(), any(InputStream.class), anyBoolean(),
        anyBoolean())).thenReturn(createdDocument);

    resource.createSimpleDocument(uploadData, FILENAME);

    ArgumentCaptor<SimpleDocument> document = ArgumentCaptor.forClass(SimpleDocument.class);
    verify(attachmentService).createAttachment(document.capture(), any(InputStream.class),
        anyBoolean(), anyBoolean());
    assertThat(document.getValue().getForeignId(), is(PUBLICATION_ID));
    assertThat(document.getValue().getInstanceId(), is(COMPONENT_ID));
    assertThat(checkedOperations(), contains(AccessControlOperation.CREATION));
  }

  private void userIsAuthorized(final boolean authorized) {
    when(documentAccessController.isUserAuthorized(eq(USER_ID), any(SimpleDocument.class),
        any(AccessControlContext.class))).thenReturn(authorized);
  }

  private Set<AccessControlOperation> checkedOperations() {
    ArgumentCaptor<AccessControlContext> context =
        ArgumentCaptor.forClass(AccessControlContext.class);
    verify(documentAccessController).isUserAuthorized(eq(USER_ID), any(SimpleDocument.class),
        context.capture());
    return context.getValue().getOperations();
  }

  private static SimpleDocumentUploadData uploadDataOf(final Integer versionType) {
    byte[] content = "a content".getBytes(StandardCharsets.UTF_8);
    RequestFile file = mock(RequestFile.class);
    when(file.getName()).thenReturn(FILENAME);
    when(file.getSize()).thenReturn((long) content.length);
    when(file.getInputStream()).thenReturn(new ByteArrayInputStream(content));
    SimpleDocumentUploadData data = mock(SimpleDocumentUploadData.class);
    when(data.getRequestFile()).thenReturn(file);
    when(data.getDocumentTemplate()).thenReturn(Optional.empty());
    when(data.getForeignId()).thenReturn(PUBLICATION_ID);
    when(data.getLanguage()).thenReturn("fr");
    when(data.getTitle()).thenReturn("a title");
    when(data.getVersionType()).thenReturn(versionType);
    return data;
  }

  private static class SimpleDocumentResourceCreator4Test extends SimpleDocumentResourceCreator {

    private final User user;
    private final WebResourceUri uri;
    private final HttpRequest request = mock(HttpRequest.class);

    protected SimpleDocumentResourceCreator4Test() {
      this.user = mock(User.class);
      when(user.getId()).thenReturn(USER_ID);
      when(user.getUserPreferences()).thenReturn(
          new UserPreferences(USER_ID, "fr", ZoneId.of("Europe/Paris"), null, null, false,
              false, false, UserMenuDisplay.ALL));
      this.uri = mock(WebResourceUri.class, RETURNS_DEEP_STUBS);
    }

    @Override
    protected User getUser() {
      return user;
    }

    @Override
    protected UserPreferences getUserPreferences() {
      return user.getUserPreferences();
    }

    @Override
    public String getComponentId() {
      return COMPONENT_ID;
    }

    @Override
    public WebResourceUri getUri() {
      return uri;
    }

    @Override
    public HttpRequest getHttpRequest() {
      return request;
    }
  }
}
