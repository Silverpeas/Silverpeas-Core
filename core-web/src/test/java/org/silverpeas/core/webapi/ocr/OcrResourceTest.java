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
package org.silverpeas.core.webapi.ocr;

import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.silverpeas.core.web.WebResourceUri;
import org.silverpeas.core.util.file.FileRepositoryManager;
import jakarta.ws.rs.core.UriBuilder;
import jakarta.ws.rs.NotSupportedException;
import jakarta.ws.rs.WebApplicationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.document.text.DocumentText;
import org.silverpeas.core.document.text.DocumentTextExtractionService;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class OcrResourceTest {
  @Mock private AttachmentService attachments;
  @Mock private SimpleDocument doc;
  @Mock private User user;
  @Mock private DocumentTextExtractionService service;
  @Mock private ExtractionJobs jobs;
  @Mock private WebResourceUri uri;
  private AutoCloseable mocks;
  @InjectMocks private final OcrResource resource = new OcrResource() {
    @Override public WebResourceUri getUri() {
      return uri;
    }

    @Override protected User getUser() {
      return user;
    }
  };

  @BeforeEach
  void setup() {
    mocks = MockitoAnnotations.openMocks(this);
    when(attachments.searchDocumentById(any(SimpleDocumentPK.class), eq("fr"))).thenReturn(doc);
    when(doc.getLastPublicVersion()).thenReturn(doc);
  }

  @AfterEach
  void releaseMocks() throws Exception {
    mocks.close();
  }

  @Test
  void accessAndDownloadMustBothBeAllowed() {
    assertThrows(ForbiddenException.class, () -> resource.attachment("4", "fr", null));
    when(doc.canBeAccessedBy(user)).thenReturn(true);
    assertThrows(ForbiddenException.class, () -> resource.text("4", "fr", 1));
    verify(doc, never()).getAttachmentPath();
  }

  private void allowDownload() {
    when(doc.canBeAccessedBy(user)).thenReturn(true);
    when(doc.isDownloadAllowedForRolesFrom(user)).thenReturn(true);
    when(doc.getContentType()).thenReturn("application/pdf");
    when(doc.getFilename()).thenReturn("file.pdf");
    when(doc.getAttachmentPath()).thenReturn("file.pdf");
  }

  @Test
  void returnsOnlyRequestedPage() throws Exception {
    allowDownload();
    when(service.extract(any())).thenReturn(new DocumentText(List.of(
        new DocumentText.Page(1, "first", ""), new DocumentText.Page(2, "native", "BAMAS")),
        true, "full"));
    try (var response = resource.attachment("4", "fr", 2)) {
      String json = response.getEntity().toString();
      assertTrue(json.contains("BAMAS"));
      assertFalse(json.contains("first"));
    }
    try (var response = resource.text("4", "fr", null)) {
      assertEquals("full", response.getEntity());
    }
    try (var response = resource.text("4", "fr", 2)) {
      assertEquals("native\n\nBAMAS", response.getEntity());
    }
    assertThrows(NotFoundException.class, () -> resource.attachment("4", "fr", 3));
  }

  @Test
  void uploadIsDeletedAfterSuccessAndFailure() throws Exception {
    var file = org.mockito.ArgumentCaptor.forClass(File.class);
    when(service.extract(file.capture())).thenReturn(new DocumentText(List.of(), true, ""))
        .thenThrow(new IOException("read failed"));
    try (var limits = mockStatic(FileRepositoryManager.class)) {
      limits.when(FileRepositoryManager::getUploadMaximumFileSize).thenReturn(10L);
      try (var response = resource.upload(input("%PDF-1.7"))) {
        assertEquals(200, response.getStatus());
        assertFalse(file.getValue().exists());
      }
      assertThrows(jakarta.ws.rs.ServiceUnavailableException.class,
          () -> resource.upload(input("%PDF-1.7")));
      assertFalse(file.getValue().exists());
      assertThrows(NotSupportedException.class, () -> resource.upload(input("hello")));
      var error = assertThrows(WebApplicationException.class,
          () -> resource.upload(input("%PDF-123456")));
      assertEquals(413, error.getResponse().getStatus());
    }
  }

  @Test
  void uploadLimitAppliesAcrossBufferReads() throws Exception {
    String pdf = "%PDF-" + "0".repeat(8192);
    when(service.extract(any())).thenReturn(new DocumentText(List.of(), true, ""));
    try (var limits = mockStatic(FileRepositoryManager.class)) {
      limits.when(FileRepositoryManager::getUploadMaximumFileSize).thenReturn((long) pdf.length());
      try (var response = resource.upload(input(pdf))) {
        assertEquals(200, response.getStatus());
      }
      var error = assertThrows(WebApplicationException.class, () -> resource.upload(input(pdf + "0")));
      assertEquals(413, error.getResponse().getStatus());
    }
  }

  private ByteArrayInputStream input(String data) {
    return new ByteArrayInputStream(data.getBytes(StandardCharsets.US_ASCII));
  }

  @Test
  void guestCannotSubmitPdf() {
    when(user.isAccessGuest()).thenReturn(true);
    assertThrows(ForbiddenException.class, () -> resource.upload(input("%PDF-1.7")));
    verifyNoInteractions(service);
  }

  @Test
  void jobLocationAndStatusUseAuthenticatedOwner() {
    allowDownload();
    when(user.getId()).thenReturn("owner");
    when(uri.getBaseUriBuilder()).thenReturn(UriBuilder.fromUri("http://localhost/services/"));
    when(jobs.start(eq("owner"), any())).thenReturn("ticket");
    when(jobs.status("owner", "ticket")).thenReturn("complete");
    try (var response = resource.start("4", "fr")) {
      assertEquals(202, response.getStatus());
      assertEquals("/services/ocr/jobs/ticket", response.getLocation().getPath());
    }
    try (var response = resource.status("ticket")) {
      assertTrue(response.getEntity().toString().contains("complete"));
    }
  }

  @Test
  void everyEndpointDescribesItsResponse() {
    assertTrue(OcrResource.class.isAnnotationPresent(io.swagger.v3.oas.annotations.tags.Tag.class));
    for (var method : OcrResource.class.getDeclaredMethods()) {
      if (method.isAnnotationPresent(jakarta.ws.rs.Path.class)) {
        assertFalse(method.getAnnotation(io.swagger.v3.oas.annotations.Operation.class)
            .summary().isBlank());
        var responses = method.getAnnotationsByType(io.swagger.v3.oas.annotations.responses.ApiResponse.class);
        assertTrue(java.util.Arrays.stream(responses)
            .anyMatch(r -> r.responseCode().startsWith("2") && r.content().length > 0));
      }
    }
  }
}
