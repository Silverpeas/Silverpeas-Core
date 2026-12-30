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
package org.silverpeas.core.index.indexing.model;

import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.index.indexing.IndexFileManager;
import org.silverpeas.core.index.indexing.IndexingLogger;
import org.silverpeas.core.index.indexing.parser.ParserManager;
import org.silverpeas.core.document.text.PdfOcrTest;
import org.silverpeas.core.index.search.model.IndexSearcher;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedBeans;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.when;

@EnableSilverTestEnv(context = JEETestContext.class)
@TestManagedBeans({IndexManager.class, IndexSearcher.class})
class PdfIndexSearchTest {
  private static final String COMPONENT = "kmelia1";
  private static final String PDF = "application/pdf";

  @TestManagedMock
  private ParserManager parsers;

  @Test
  void reindexReplaceAndRemoveScannedAttachment(@TempDir Path root) throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    new IndexingLogger().init();
    IndexFileManager.configure(root.resolve("index") + File.separator);
    var file = root.resolve("attachment.pdf");
    var key = new IndexEntryKey(COMPONENT, "Publication", "42");
    var manager = IndexManager.get();
    PdfOcrTest.scannedFile(file, "Livraison accélérée");
    var disabled = PdfOcrTest.indexingParser(false);
    var enabled = PdfOcrTest.indexingParser(true);
    when(parsers.getParser(PDF)).thenReturn(Optional.of(disabled));
    index(key, file);
    assertEquals(0, matches("livraison"));

    when(parsers.getParser(PDF)).thenReturn(Optional.of(enabled));
    index(key, file);
    assertEquals(1, matches("livraison"));

    PdfOcrTest.scannedFile(file, "Facturation annuelle");
    index(key, file);
    assertEquals(0, matches("livraison"));
    assertEquals(1, matches("facturation"));

    manager.removeIndexEntry(key);
    manager.flush();
    assertEquals(0, matches("facturation"));
  }

  @Test
  void badPdfAndUnavailableStorageDoNotBlockIndexing(@TempDir Path root) throws Exception {
    new IndexingLogger().init();
    IndexFileManager.configure(root.resolve("index") + File.separator);
    var workspace = Files.createDirectory(root.resolve("workspaces"));
    // A regular file prevents creating the derived directory even when running as root.
    Files.createFile(root.resolve("derived-text"));
    var parser = PdfOcrTest.indexingParser(true, false, workspace);
    when(parsers.getParser(PDF)).thenReturn(Optional.of(parser));
    var broken = Files.writeString(workspace.resolve("broken.pdf"), "%PDF-1.7 truncated");
    var valid = workspace.resolve("valid.pdf");
    PdfOcrTest.mixedFile(valid, "TemoinNatif");
    var entry = new FullIndexEntry(new IndexEntryKey(COMPONENT, "Publication", "71"));
    entry.setCreationDate(new Date());
    entry.setCreationUser("0");
    entry.setTitle("TemoinTitre");
    entry.addFileContent(broken.toString(), "UTF-8", PDF, "fr");
    entry.addFileContent(valid.toString(), "UTF-8", PDF, "fr");
    IndexManager.get().addIndexEntry(entry);
    IndexManager.get().flush();
    assertEquals(1, matches("TemoinTitre"));
    assertEquals(1, matches("TemoinNatif"));
    if (System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null) {
      assertEquals(1, matches("Coralline"));
    }
    index(new IndexEntryKey(COMPONENT, "Publication", "72"), broken, "TemoinSuivant", new Date());
    assertEquals(1, matches("TemoinSuivant"));
    assertEquals(1, matches("TemoinTitre"));
  }

  @Test
  void missingOcrKeepsNativeTextAndAllowsRetry(@TempDir Path root) throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    new IndexingLogger().init();
    IndexFileManager.configure(root.resolve("index") + File.separator);
    var workspace = Files.createDirectory(root.resolve("workspaces"));
    var file = workspace.resolve("mixed.pdf");
    PdfOcrTest.mixedFile(file, "TemoinNatif");
    var key = new IndexEntryKey(COMPONENT, "Publication", "73");
    var unavailable = PdfOcrTest.indexingParser(true, false, workspace, root.toString());
    when(parsers.getParser(PDF)).thenReturn(Optional.of(unavailable));
    index(key, file, "TemoinTitre", new Date());
    assertEquals(1, matches("TemoinTitre"));
    assertEquals(1, matches("TemoinNatif"));
    assertEquals(0, matches("Coralline"));
    var stored = root.resolve("derived-text/mixed.pdf/content.txt");
    org.junit.jupiter.api.Assertions.assertFalse(Files.exists(stored));

    var restored = PdfOcrTest.indexingParser(true, false, workspace);
    when(parsers.getParser(PDF)).thenReturn(Optional.of(restored));
    index(key, file, "TemoinTitre", new Date());
    assertEquals(1, matches("Coralline"));
    assertEquals(1, matches("TemoinNatif"));
    org.junit.jupiter.api.Assertions.assertTrue(Files.isRegularFile(stored));
  }

  private void index(IndexEntryKey key, Path file) {
    index(key, file, "Publication", new Date());
  }

  private void index(IndexEntryKey key, Path file, String title, Date creation) {
    var entry = new FullIndexEntry(key);
    entry.setCreationDate(creation);
    entry.setCreationUser("0");
    entry.setTitle(title);
    entry.addFileContent(file.toString(), "UTF-8", PDF, "fr");
    IndexManager.get().addIndexEntry(entry);
    IndexManager.get().flush();
  }

  private int matches(String word) throws Exception {
    var query = new QueryDescription(word);
    query.addComponent(COMPONENT);
    return IndexSearcher.get().search(query).length;
  }

  @Test
  void reindexIllustratedSample(@TempDir Path root) throws Exception {
    String sample = System.getenv("OCR_SAMPLE");
    String term = System.getenv("OCR_TERM");
    assumeTrue(sample != null && term != null && System.getenv("OCR_BIN") != null &&
        System.getenv("OCR_DATA") != null);
    new IndexingLogger().init();
    IndexFileManager.configure(root.resolve("index") + File.separator);
    var key = new IndexEntryKey(COMPONENT, "Publication", "4");
    var workspace = java.nio.file.Files.createDirectory(root.resolve("workspaces"));
    var file = java.nio.file.Files.copy(Path.of(sample), workspace.resolve("sample.pdf"));
    var nativeOnly = PdfOcrTest.indexingParser(true, false);
    var illustrated = PdfOcrTest.indexingParser(true, true, workspace);
    when(parsers.getParser(PDF)).thenReturn(Optional.of(nativeOnly));
    index(key, file);
    assertEquals(0, matches(term));
    when(parsers.getParser(PDF)).thenReturn(Optional.of(illustrated));
    var creation = new Date();
    var events = root.resolve("processes.jfr");
    assertEquals(0, matches("TemoinCacheTitre"));
    int cold = countTesseract(events, () -> index(key, file, "Publication", creation));
    org.junit.jupiter.api.Assertions.assertTrue(cold > 0);
    assertEquals(1, matches(term));
    var content = java.nio.file.Files.readString(root.resolve("derived-text/sample.pdf/content.txt"));
    int pages;
    try (var pdf = org.apache.pdfbox.Loader.loadPDF(file.toFile())) {
      pages = pdf.getNumberOfPages();
    }
    assertEquals(pages, content.lines().filter(line -> line.startsWith("--- PAGE ")).count());
    assertEquals(pages, content.lines().filter("[Texte natif]"::equals).count());
    assertEquals(pages, content.lines().filter("[Texte OCR]"::equals).count());
    var restarted = PdfOcrTest.indexingParser(true, true, workspace);
    when(parsers.getParser(PDF)).thenReturn(Optional.of(restarted));
    int warm = countTesseract(events, () -> index(key, file, "TemoinCacheTitre", creation));
    assertEquals(0, warm);
    assertEquals(1, matches("TemoinCacheTitre"));
    assertEquals(1, matches(term));
    System.out.printf("Tesseract launches: initial=%d, title-only=%d%n", cold, warm);
  }

  private int countTesseract(Path events, Runnable operation) throws Exception {
    try (var recording = new Recording()) {
      recording.enable("jdk.ProcessStart").withoutStackTrace();
      recording.start();
      operation.run();
      recording.stop();
      recording.dump(events);
    }
    return (int) RecordingFile.readAllEvents(events).stream()
        .filter(event -> event.getEventType().getName().equals("jdk.ProcessStart"))
        .filter(event -> event.getString("command").contains("tesseract")).count();
  }
}
