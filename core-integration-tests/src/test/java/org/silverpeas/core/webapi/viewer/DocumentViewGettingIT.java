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

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.silverpeas.core.contribution.attachment.model.SimpleDocument;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.test.integration.web.Authentication;
import org.silverpeas.core.test.integration.web.WebClient;
import org.silverpeas.core.test.integration.web.WebResourceGettingTest;

import java.io.IOException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HAMMETT_API_TOKEN;
import static org.silverpeas.core.test.integration.data.CommonDataSet.HOMER_API_TOKEN;

/**
 * Integration tests on the getting of the view of an attachment by the DocumentViewResource web
 * service, the attachment being converted by the viewer.
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData("viewer-dataset.sql")
class DocumentViewGettingIT implements WebResourceGettingTest {

  @RegisterExtension
  final WebClient webClient = new WebClient();

  private SimpleDocument document;

  @BeforeEach
  void attachADocument() throws IOException {
    document = AttachedPdf.attach();
  }

  @Test
  void getTheViewOfAnAttachment() {
    DocumentViewEntity entity = getAt(aResourceURI(), DocumentViewEntity.class);

    assertThat(entity, notNullValue());
    assertThat(entity.getURI().toString(), endsWith(aResourceURI()));
    assertThat(entity.getDocumentId(), is(document.getId()));
    assertThat(entity.getOriginalFileName(), is(AttachedPdf.FILE_NAME));
    assertThat(entity.getWidth(), not(emptyOrNullString()));
    assertThat(entity.getHeight(), not(emptyOrNullString()));
    assertThat(entity.getViewerUri(), not(emptyOrNullString()));
  }

  @Test
  void gettingTheViewOfAnAttachmentByAUserWithoutAccessToItsApplication() {
    try (Response response = getAt(aResourceURI(), MediaType.APPLICATION_JSON_TYPE,
        Authentication.apiToken(HAMMETT_API_TOKEN), Response.class)) {
      assertThat(response.getStatus(), is(Response.Status.FORBIDDEN.getStatusCode()));
    }
  }

  @Override
  public WebClient webClient() {
    return webClient;
  }

  @Override
  public String aResourceURI() {
    return "view/attachment/" + document.getId();
  }

  @Override
  public String anUnexistingResourceURI() {
    return "view/attachment/0f8a7a04-5f8e-4b6f-9b14-4cb0d0a2f000";
  }

  @Override
  public String apiToken() {
    return HOMER_API_TOKEN;
  }
}
