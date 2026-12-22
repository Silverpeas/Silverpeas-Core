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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.silverpeas.core.contribution.converter.DocumentFormat.*;

/**
 * Test the conversion of documents with an OpenOffice server.
 * @author Yohann Chastagnier
 */
@IntegrationTest
class ToHTMLConverterIT extends AbstractConverterIntegrationTest {

  private static final String ODT_DOCUMENT_NAME = "API_REST_Silverpeas.odt";
  private static final String DOC_DOCUMENT_NAME = "API_REST_Silverpeas.doc";
  private static final String RTF_DOCUMENT_NAME = "file.rtf";

  private ToHTMLConverter converter;

  public ToHTMLConverterIT() {
  }

  @BeforeEach
  void setUp() throws Exception {
    document = getDocumentNamed(ODT_DOCUMENT_NAME);
    assertThat(document.exists(), is(true));
    converter = DocumentFormatConverterProvider.getToHTMLConverter();
  }

  @AfterEach
  void tearDown() throws Exception {
  }

  @Test
  void convertAnODTDocumentToHTML() {
    final File convertedDocument = converter.convert(document, inFormat(html));
    assertThat(convertedDocument.exists(), is(true));
  }

  @Test
  void convertAnDocDocumentToHTML() throws Exception {
    final File convertedDocument =
        converter.convert(getDocumentNamed(DOC_DOCUMENT_NAME), inFormat(html));
    assertThat(convertedDocument.exists(), is(true));
  }

  @Test
  void convertAnRtfDocumentToHTML() throws Exception {
    final File convertedDocument =
        converter.convert(getDocumentNamed(RTF_DOCUMENT_NAME), inFormat(html));
    assertThat(convertedDocument.exists(), is(true));
  }

  @Test
  void convertAnRtfInputStreamToHTMLOutputStream() throws Exception {
    try(InputStream rtfDocument = openDocumentNamedInputStream()) {
      ByteArrayOutputStream htmlDocument = new ByteArrayOutputStream();
      converter.convert(rtfDocument, inFormat(rtf), htmlDocument, inFormat(html));
      assertThat(htmlDocument.size(), greaterThan(0));
    }
  }

  @Test
  void convertAnTxtDocumentToHTML() {
    assertThrows(DocumentFormatException.class, () -> assertConvertAnDocumentToHTML("xml"));
  }

  @Test
  void convertAnXMLDocumentToHTML() {
    assertThrows(DocumentFormatException.class, () -> assertConvertAnDocumentToHTML("xml"));
  }

  @Test
  void convertAnPDFDocumentToHTML() {
    assertThrows(DocumentFormatException.class, () -> assertConvertAnDocumentToHTML("pdf"));
  }

  public void assertConvertAnDocumentToHTML(final String extension) throws Exception {
    final File convertedDocument =
        converter.convert(getDocumentNamed("file." + extension), inFormat(html));
    assertThat(convertedDocument.exists(), is(true));
  }

  @Test
  void convertAnODTDocumentToDoc() {
    assertThrows(DocumentFormatException.class, () -> converter.convert(document, inFormat(doc)));
  }

  @Test
  void convertAnODTDocumentToRTF() {
    assertThrows(DocumentFormatException.class, () -> converter.convert(document, inFormat(rtf)));
  }

  @Test
  void convertAnODTDocumentIntoANonSupportedFormat() {
    assertThrows(DocumentFormatException.class, () -> converter.convert(document, inFormat(odt)));
  }

  private InputStream openDocumentNamedInputStream() throws Exception {
    File document = getDocumentNamed(ToHTMLConverterIT.RTF_DOCUMENT_NAME);
    return new FileInputStream(document);
  }
}
