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
package org.silverpeas.core.webapi.viewer;

import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.SimpleAttachment;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.test.integration.MavenBuild;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Date;

/**
 * A PDF document attached to a publication of the application kmelia1000 of the data set of the
 * viewer web services, to be viewed through them.
 * @author mmoquillon
 */
final class AttachedPdf {

  static final String INSTANCE_ID = "kmelia1000";
  static final String FILE_NAME = "file.pdf";

  private AttachedPdf() {
  }

  /**
   * Attaches the PDF document to a publication of the application kmelia1000.
   * @return the attached document.
   * @throws IOException if the PDF document cannot be read.
   */
  static SimpleDocument attach() throws IOException {
    File pdf = MavenBuild.getTestResourcesDirectory()
        .resolve("org/silverpeas/core/viewer")
        .resolve(FILE_NAME)
        .toFile();
    SimpleAttachment file = SimpleAttachment.builder("fr")
        .setFilename(FILE_NAME)
        .setTitle("Un document PDF")
        .setSize(pdf.length())
        .setContentType("application/pdf")
        .setCreationData("2", new Date())
        .build();
    try (InputStream content = new FileInputStream(pdf)) {
      return AttachmentService.get().createAttachment(
          new SimpleDocument(new SimpleDocumentPK(null, INSTANCE_ID), "1000", 0, false, file),
          content);
    }
  }
}
