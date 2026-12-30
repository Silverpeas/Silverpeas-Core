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
package org.silverpeas.core.contribution.attachment.permalinks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.contribution.attachment.AttachmentService;
import org.silverpeas.core.contribution.attachment.model.HistorisedDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleAttachment;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.contribution.attachment.model.SimpleDocumentPK;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.jcr.JcrIntegrationIT;
import org.silverpeas.core.util.MimeTypes;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests on the compatibility with the permalinks of the documents and of their
 * versions as they were identified before their storage in the JCR, from the service down to the
 * JCR and to the table mapping the old identifiers to the new ones.
 * @author mmoquillon
 */
class PermalinkCompatibilityServiceIT extends JcrIntegrationIT {

  private static final String INSTANCE_ID = "kmelia1";
  private static final int OLD_DOCUMENT_ID = 1000;
  private static final int OLD_VERSION_ID = 1005;

  private PermalinkCompatibilityService service;
  private HistorisedDocument document;

  @BeforeEach
  void createAVersionedDocumentWithItsOldIdentifiers() {
    service = PermalinkServiceProvider.getPermalinkCompatibilityService();
    AttachmentService attachments = AttachmentService.get();
    SimpleAttachment file = SimpleAttachment.builder("fr")
        .setFilename("test.odp")
        .setTitle("Mon document de test")
        .setSize("Ceci est un test".getBytes(StandardCharsets.UTF_8).length)
        .setContentType(MimeTypes.MIME_TYPE_OO_PRESENTATION)
        .setCreationData("1", new Date())
        .build();
    SimpleDocument created = attachments.createAttachment(
        new HistorisedDocument(new SimpleDocumentPK("-1", INSTANCE_ID), "node18", 10, file),
        new ByteArrayInputStream("Ceci est un test".getBytes(StandardCharsets.UTF_8)));
    document = (HistorisedDocument) attachments.searchDocumentById(
        new SimpleDocumentPK(created.getId(), INSTANCE_ID), "fr");

    Transaction.performInOne(() -> {
      JdbcSqlQuery.insertInto("permalinks_document")
          .withInsertParam("documentId", OLD_DOCUMENT_ID)
          .withInsertParam("documentUuid", document.getId())
          .execute();
      return JdbcSqlQuery.insertInto("permalinks_version")
          .withInsertParam("versionId", OLD_VERSION_ID)
          .withInsertParam("versionUuid", document.getId())
          .execute();
    });
  }

  @Test
  void findAVersionedDocumentByItsOldIdentifier() {
    SimpleDocument found = service.findVersionnedDocumentByOldId(OLD_DOCUMENT_ID);

    assertThat(found, notNullValue());
    assertThat(found.getId(), is(document.getId()));
    assertThat(found.getTitle(), is("Mon document de test"));
  }

  /**
   * The table of the permalinks of the versions maps the old identifiers to the identifiers the
   * versions got in the JCR at the migration of the old storage. The versions created since by Oak
   * are identified by the path of their frozen node, too long for the table, and they don't get
   * any permalink: the mapping is checked here with the identifier of the document itself.
   */
  @Test
  void findTheDocumentReferredByAnOldVersionIdentifier() {
    SimpleDocument found = service.findDocumentVersionByOldId(OLD_VERSION_ID);

    assertThat(found, notNullValue());
    assertThat(found.getId(), is(document.getId()));
  }

  @Test
  void nothingIsFoundForAnUnknownOldIdentifier() {
    assertThat(service.findVersionnedDocumentByOldId(OLD_VERSION_ID), nullValue());
    assertThat(service.findDocumentVersionByOldId(OLD_DOCUMENT_ID), nullValue());
  }
}
