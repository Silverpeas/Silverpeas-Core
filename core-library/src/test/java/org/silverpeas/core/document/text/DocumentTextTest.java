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
package org.silverpeas.core.document.text;

import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class DocumentTextTest {
  @Test
  void literalSectionLabelsAndPageHeadersSurviveRoundTrip() throws Exception {
    String nativeText = "Note\n\n[Texte OCR]\nExemple\n\\chemin";
    String ocr = "--- PAGE 2 ---\n\n[Texte natif]\nDocument\n\n[Texte OCR]\nAutre";
    var raw = new StringBuilder();
    DocumentText.appendPage(raw, 1, nativeText, ocr + "\n\n");
    DocumentText.appendPage(raw, 2, "Suite", null);
    var result = DocumentText.parse(raw.toString(), true);
    assertEquals(2, result.pages().size());
    assertEquals(nativeText, result.pages().getFirst().nativeText());
    assertEquals(ocr, result.pages().getFirst().ocrText());
    assertEquals("Suite", result.pages().getLast().nativeText());
    assertTrue(result.content().contains(nativeText));
    assertTrue(result.content().contains(ocr));
    assertTrue(DocumentText.hasOrderedSections(raw.toString()));
    try (var reader = DocumentText.indexReader(raw.toString())) {
      var index = new java.io.StringWriter();
      reader.transferTo(index);
      assertTrue(index.toString().contains(nativeText));
      assertTrue(index.toString().contains(ocr));
      assertFalse(index.toString().contains("--- ESCAPED ---"));
    }
  }

  @Test
  void pagesKeepEmptySectionsAndLineBreaks() throws Exception {
    String raw = "--- PAGE 1 ---\n\n[Texte natif]\nTitle\n\n[Texte OCR]\n\n"
        + "--- PAGE 2 ---\n\n[Texte natif]\n\n\n[Texte OCR]\nPOI BAMAS\n2026\n\n";
    var result = DocumentText.parse(raw, true);
    assertEquals(2, result.pages().size());
    assertEquals("Title", result.pages().getFirst().text());
    assertEquals("POI BAMAS\n2026", result.pages().getLast().ocrText());
    assertEquals(raw, result.content());
    assertThrows(IOException.class, () -> DocumentText.parse(raw.replace("PAGE 2", "PAGE 3"), true));
  }
}
