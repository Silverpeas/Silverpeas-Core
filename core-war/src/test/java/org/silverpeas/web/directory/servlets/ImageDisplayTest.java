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
package org.silverpeas.web.directory.servlets;

import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.io.file.AttachmentUrlLinkProcessor;
import org.silverpeas.core.io.file.SilverpeasFileProvider;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.util.URLUtil;
import org.silverpeas.core.util.file.FileRepositoryManager;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@EnableSilverTestEnv(context = JEETestContext.class)
class ImageDisplayTest {

  private static final String ATTACHMENT_ID = "7bbb14ef-e20d-4bcb-847f-c25e480d1c66";
  /**
   * The application URL as a path relative to the avatar directory, like in the reported attack
   * (/display/avatar/silverpeas/File/...).
   */
  private static final String APPLICATION_PATH =
      "/" + URLUtil.getApplicationURL().replaceFirst("^/", "");

  @TempDir
  Path attachmentDir;

  @BeforeEach
  void setUpAttachment(@TestManagedMock AttachmentService attachmentService) throws IOException {
    File attachmentFile = attachmentDir.resolve("secret.jpg").toFile();
    FileUtils.writeStringToFile(attachmentFile, "hello world!", StandardCharsets.UTF_8);
    SimpleDocument attachment = mock(SimpleDocument.class);
    when(attachment.getAttachmentPath()).thenReturn(attachmentFile.getPath());
    when(attachmentService.searchDocumentById(any(SimpleDocumentPK.class), any()))
        .thenReturn(attachment);
    SilverpeasFileProvider.addProcessor(new AttachmentUrlLinkProcessor());
  }

  @AfterEach
  void deleteAvatars() {
    FileUtils.deleteQuietly(new File(FileRepositoryManager.getAvatarPath()));
  }

  @Test
  void getAvatarName() {
    HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
    Mockito.when(request.getPathInfo()).thenReturn("jbarbier.jpg");
    ImageDisplay display = new ImageDisplay();
    String result = display.getAvatar(request);
    String expectedResult = "jbarbier.jpg";
    assertEquals(expectedResult, result, "Verifying avatar name");
  }

  @Test
  void anAvatarIsSent() throws IOException {
    byte[] avatar = saveAvatar("jbarbier.jpg");
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    HttpServletResponse response = mockResponse(content);

    new ImageDisplay().doGet(requestOf("/jbarbier.jpg"), response);

    verify(response, never()).setStatus(HttpServletResponse.SC_NOT_FOUND);
    assertArrayEquals(avatar, content.toByteArray());
  }

  @Test
  void aFileThatIsNotAnImageIsNotSent() throws IOException {
    saveAvatar("jbarbier.txt");
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    HttpServletResponse response = mockResponse(content);

    new ImageDisplay().doGet(requestOf("/jbarbier.txt"), response);

    verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
    verify(response, never()).getOutputStream();
  }

  @Test
  void anAttachmentIsNeverSentForAnAvatarReferringItsDownloadLink() throws IOException {
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    HttpServletResponse response = mockResponse(content);

    new ImageDisplay().doGet(
        requestOf(APPLICATION_PATH + "/File/" + ATTACHMENT_ID + "/avatar.jpg"), response);

    verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
    verify(response, never()).getOutputStream();
  }

  @Test
  void anAttachmentIsNeverSentForAnAvatarReferringItsUrl() throws IOException {
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    HttpServletResponse response = mockResponse(content);

    new ImageDisplay().doGet(requestOf(APPLICATION_PATH +
        "/attached_file/componentId/kmelia1/attachmentId/" + ATTACHMENT_ID +
        "/lang/fr/name/avatar.jpg"), response);

    verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
    verify(response, never()).getOutputStream();
  }

  private static byte[] saveAvatar(final String name) throws IOException {
    Path avatar = Path.of(FileRepositoryManager.getAvatarPath(), name);
    Files.createDirectories(avatar.getParent());
    byte[] content = ("avatar " + name).getBytes(StandardCharsets.UTF_8);
    Files.write(avatar, content);
    return content;
  }

  private static HttpServletRequest requestOf(final String pathInfo) {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getPathInfo()).thenReturn(pathInfo);
    return request;
  }

  private static HttpServletResponse mockResponse(final ByteArrayOutputStream content)
      throws IOException {
    HttpServletResponse response = mock(HttpServletResponse.class);
    when(response.getOutputStream()).thenReturn(new ServletOutputStream() {
      @Override
      public boolean isReady() {
        return true;
      }

      @Override
      public void setWriteListener(final WriteListener writeListener) {
        // not used in tests
      }

      @Override
      public void write(final int b) {
        content.write(b);
      }
    });
    return response;
  }
}
