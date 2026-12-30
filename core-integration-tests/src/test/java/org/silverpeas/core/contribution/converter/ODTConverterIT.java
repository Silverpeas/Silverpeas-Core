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
package org.silverpeas.core.contribution.converter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.integration.IntegrationTest;

import jakarta.inject.Inject;
import java.io.File;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.silverpeas.core.contribution.converter.DocumentFormat.*;

/**
 * Test the conversion of documents with an OpenOffice server.
 */
@IntegrationTest
class ODTConverterIT extends AbstractConverterIntegrationTest {

  private static final String DOCUMENT_NAME = "API_REST_Silverpeas.odt";
  private static final String WRONG_DOCUMENT_NAME = "API_REST_Silverpeas.doc";

  @Inject
  private ODTConverter converter;

  public ODTConverterIT() {
  }

  @BeforeEach
  void setUp() throws Exception {
    document = getDocumentNamed(DOCUMENT_NAME);
    assertThat(document.exists(), is(true));
  }

  @AfterEach
  void tearDown() {
  }

  @Test
  void convertAnODTDocumentToPDF() {
    File convertedDocument = converter.convert(document, inFormat(pdf));
    assertThat(convertedDocument.exists(), is(true));
    //assertThat((Long)convertedDocument.length(), greaterThanOrEqualTo(143312l));
  }

  @Test
  void convertAnODTDocumentToDoc() {
    File convertedDocument = converter.convert(document, inFormat(doc));
    assertThat(convertedDocument.exists(), is(true));
    //assertThat((Long)convertedDocument.length(), greaterThanOrEqualTo(155000l));
  }

  @Test
  void convertAnODTDocumentToRTF() {
    File convertedDocument = converter.convert(document, inFormat(rtf));
    assertThat(convertedDocument.exists(), is(true));
    //assertThat((Long)convertedDocument.length(), greaterThanOrEqualTo(1333739l));
  }

  @Test
  void convertANonODTDocument() {
    File wrongDocument = getDocumentNamed(WRONG_DOCUMENT_NAME);
    assertThat(wrongDocument.exists(), is(true));
    assertThrows(DocumentFormatException.class,
        () -> converter.convert(wrongDocument, inFormat(pdf)));
  }

  @Test
  void convertAnODTDocumentIntoANonSupportedFormat() {
    assertThrows(DocumentFormatException.class, () -> converter.convert(document, inFormat(odt)));
  }

}
