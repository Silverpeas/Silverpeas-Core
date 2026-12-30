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

import org.apache.pdfbox.pdmodel.PDDocument;
import org.silverpeas.core.index.indexing.parser.tika.TikaParser;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.tika.metadata.Metadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
public class PdfOcrTest {
  @TempDir
  Path directory;

  private static SettingBundle settings(boolean enabled) {
    var settings = mock(SettingBundle.class);
    when(settings.getBoolean("pdf.ocr.enabled", false)).thenReturn(enabled);
    when(settings.getInteger("pdf.ocr.cache.maxMiB", 32)).thenReturn(32);
    when(settings.getString("pdf.ocr.cache.revision", "1")).thenReturn("1");
    when(settings.getString("pdf.ocr.tesseractPath", ""))
        .thenReturn(System.getenv().getOrDefault("OCR_BIN", ""));
    when(settings.getString("pdf.ocr.tessdataPath", ""))
        .thenReturn(System.getenv().getOrDefault("OCR_DATA", ""));
    when(settings.getString("pdf.ocr.languages", "fra")).thenReturn("fra");
    when(settings.getInteger("pdf.ocr.timeoutSeconds", 120)).thenReturn(30);
    when(settings.getInteger("pdf.ocr.failureThreshold", 3)).thenReturn(3);
    when(settings.getInteger("pdf.ocr.retryDelaySeconds", 60)).thenReturn(60);
    when(settings.getInteger("pdf.ocr.maxPages", 20)).thenReturn(1);
    return settings;
  }

  private static void page(PDDocument doc, String nativeText, String scan) throws Exception {
    var page = new PDPage();
    doc.addPage(page);
    try (var stream = new PDPageContentStream(doc, page)) {
      stream.beginText();
      stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 14);
      stream.newLineAtOffset(30, 30);
      stream.showText(nativeText);
      stream.endText();
      if (scan != null) {
        var image = new BufferedImage(1200, 300, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, 1200, 300);
        graphics.setColor(Color.BLACK);
        graphics.setFont(new Font("SansSerif", Font.PLAIN, 64));
        graphics.drawString(scan, 50, 150);
        graphics.dispose();
        stream.drawImage(LosslessFactory.createFromImage(doc, image), 50, 400, 500, 125);
      }
    }
  }

  private String extract(SettingBundle settings) throws Exception {
    return extract(new DocumentTextExtractionService(settings));
  }

  private String extract(DocumentTextExtractionService parser) throws Exception {
    var file = Files.createTempFile(directory, "test", ".pdf");
    try (var doc = new PDDocument()) {
      page(doc, "Natif", "Ignorer");
      page(doc, "Page 2 sur 4", "Livraison accélérée");
      page(doc, "", "Plafond");
      page(doc, "Dernier", null);
      doc.save(file.toFile());
    }
    var original = Files.readAllBytes(file);
    var result = new StringWriter();
    try (var reader = parser.read(file.toFile(), new Metadata(), "doc-15687")) {
      reader.transferTo(result);
    }
    assertArrayEquals(original, Files.readAllBytes(file));
    var text = result.toString();
    assertTrue(text.contains("Dernier"), text);
    assertEquals(1, text.split("Natif", -1).length - 1);
    assertFalse(text.contains("Ignorer"));
    assertFalse(text.contains("Plafond"));
    return text;
  }

  @Test
  void consecutiveFailuresPauseAndOnlyOneProbeIsAllowed() throws Exception {
    var now = new java.util.concurrent.atomic.AtomicLong();
    var gate = new TesseractCircuitBreaker(3, 60, now::get);
    assertNull(gate.execute(() -> null));
    assertEquals("", gate.execute(() -> ""));
    for (int i = 0; i < 2; i++) {
      assertThrows(java.io.IOException.class, () -> gate.execute(() -> {
        throw new java.io.IOException();
      }));
    }
    assertFalse(gate.suspended());
    assertNull(gate.execute(() -> null));
    now.set(59_999_999_999L);
    assertNull(gate.execute(() -> fail("suspended")));
    now.incrementAndGet();
    assertNull(gate.execute(() -> {
      assertNull(gate.execute(() -> fail("second probe")));
      return null;
    }));
    assertTrue(gate.suspended());
    now.addAndGet(60_000_000_000L);
    assertEquals("ok", gate.execute(() -> "ok"));
    assertFalse(gate.suspended());
  }

  @Test
  void outageAcrossDocumentsAndAutomaticRecovery() throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    var executable = directory.resolve("tesseract");
    var calls = directory.resolve("calls");
    Files.writeString(executable, "#!/bin/sh\necho failure >> '" + calls + "'\nexit 1\n");
    assertTrue(executable.toFile().setExecutable(true));
    var config = settings(true);
    when(config.getString("pdf.ocr.tesseractPath", "")).thenReturn(directory.toString());
    var now = new java.util.concurrent.atomic.AtomicLong();
    var parser = new DocumentTextExtractionService(config, new PdfOcrCache(), now::get);
    for (int i = 0; i < 3; i++) {
      assertFalse(extract(parser).contains("Livraison"));
    }
    long failedCalls = Files.size(calls);
    assertTrue(failedCalls > 0);
    assertFalse(extract(parser).contains("Livraison"));
    assertEquals(failedCalls, Files.size(calls));
    when(config.getString("pdf.ocr.tesseractPath", "")).thenReturn(System.getenv("OCR_BIN"));
    assertFalse(extract(parser).contains("Livraison"));
    now.set(60_000_000_000L);
    assertTrue(extract(parser).contains("Livraison"));
  }

  @Test
  void serviceReusesPersistedPagesWithoutAnotherRecognition() throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    var workspace = Files.createDirectory(directory.resolve("workspaces"));
    var pdf = workspace.resolve("sample.pdf");
    mixedFile(pdf, "Native");
    var config = settings(true);
    var service = new DocumentTextExtractionService(config, new PdfOcrCache(() -> workspace));
    var result = service.extract(pdf.toFile());
    assertTrue(result.complete());
    assertEquals(2, result.pages().size());
    assertTrue(result.pages().getLast().ocrText().contains("Coralline"));
    var persisted = directory.resolve("derived-text/sample.pdf/content.txt");
    var timestamp = Files.getLastModifiedTime(persisted);
    var restarted = new DocumentTextExtractionService(config, new PdfOcrCache(() -> workspace));
    assertEquals(result, restarted.extract(pdf.toFile()));
    assertEquals(timestamp, Files.getLastModifiedTime(persisted));
  }

  @Test
  void disabledOcrReadsNativeBufferWithoutDuplicatingPages() throws Exception {
    var file = directory.resolve("native-only.pdf");
    try (var doc = new PDDocument()) {
      for (int i = 0; i < 30; i++) {
        page(doc, "NativeText" + i, null);
      }
      doc.save(file.toFile());
    }
    var service = new DocumentTextExtractionService(settings(false));
    try (var reader = service.read(file.toFile(), new Metadata(), "native")) {
      assertTrue(reader instanceof org.apache.commons.io.input.CharSequenceReader);
      var output = new StringWriter();
      reader.transferTo(output);
      assertTrue(output.toString().contains("NativeText29"));
      assertFalse(output.toString().contains("[Texte natif]"));
    }
  }

  @Test
  void disabled() throws Exception {
    var config = settings(false);
    assertFalse(extract(config).contains("Livraison"));
    verify(config, never()).getString("pdf.ocr.languages", "fra");
  }

  @Test
  void unavailable() throws Exception {
    var config = settings(true);
    when(config.getString("pdf.ocr.tesseractPath", "")).thenReturn(directory.toString());
    when(config.getString("pdf.ocr.tessdataPath", "")).thenReturn("");
    assertFalse(extract(config).contains("Livraison"));
    verify(config).getString("pdf.ocr.languages", "fra");
  }

  @Test
  void mixedPdfWithFrenchModel() throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    String text = extract(settings(true));
    assertTrue(text.contains("accélérée"), text);
  }

  @Test
  void missingModelKeepsNativeText() throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    var config = settings(true);
    when(config.getString("pdf.ocr.languages", "fra")).thenReturn("fra+zzz");
    assertFalse(extract(config).contains("Livraison"));
  }

  @Test
  void nativePagesDoNotStartOcr() throws Exception {
    var file = directory.resolve("native.pdf");
    try (var doc = new PDDocument()) {
      page(doc, "Natif", null);
      doc.save(file.toFile());
    }
    var config = settings(true);
    try (var reader = new DocumentTextExtractionService(config).read(file.toFile(), new Metadata(), "native")) {
      assertTrue(reader.read() >= 0);
    }
  }

  @Test
  void timeoutReleasesSlotForNextFile() throws Exception {
    assumeTrue(Files.isExecutable(Path.of("/bin/sh")));
    var executable = directory.resolve("tesseract");
    Files.writeString(executable, """
        #!/bin/sh
        case "$1" in
          "") exit 0 ;;
          --list-langs) echo "List of available languages (1):"; echo fra ;;
          *) exec sleep 15 ;;
        esac
        """);
    assertTrue(executable.toFile().setExecutable(true));
    var config = settings(true);
    when(config.getString("pdf.ocr.tesseractPath", "")).thenReturn(directory.toString());
    when(config.getString("pdf.ocr.tessdataPath", "")).thenReturn("");
    when(config.getInteger("pdf.ocr.timeoutSeconds", 120)).thenReturn(2);
    var parser = new DocumentTextExtractionService(config);
    assertTimeout(java.time.Duration.ofSeconds(8), () -> {
      assertFalse(extract(parser).contains("Livraison"));
      assertFalse(extract(parser).contains("Livraison"));
    });
    verify(config, times(2)).getString("pdf.ocr.languages", "fra");
  }

  @Test
  void concurrentDocumentsShareOneSlot() throws Exception {
    assumeTrue(Files.isExecutable(Path.of("/bin/sh")));
    var executable = directory.resolve("tesseract");
    Files.writeString(executable, """
        #!/bin/sh
        case "$1" in
          "") exit 0 ;;
          --list-langs) echo "List of available languages (1):"; echo fra ;;
          *)
            cd "$(dirname "$0")" || exit 1
            mkdir active || touch overlap
            echo page >> calls
            sleep 1
            rmdir active
            ;;
        esac
        """);
    assertTrue(executable.toFile().setExecutable(true));
    var config = settings(true);
    when(config.getString("pdf.ocr.tesseractPath", "")).thenReturn(directory.toString());
    when(config.getString("pdf.ocr.tessdataPath", "")).thenReturn("");
    when(config.getInteger("pdf.ocr.maxConcurrent", 1)).thenReturn(1);
    var parser = new DocumentTextExtractionService(config);
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var first = pool.submit(() -> extract(parser));
      var second = pool.submit(() -> extract(parser));
      first.get();
      second.get();
    }
    assertEquals(2, Files.readAllLines(directory.resolve("calls")).size());
    assertFalse(Files.exists(directory.resolve("overlap")));
  }

  public static TikaParser indexingParser(boolean enabled) {
    return indexingParser(enabled, false);
  }

  public static TikaParser indexingParser(boolean enabled, boolean embedded) {
    return indexingParser(enabled, embedded, null);
  }

  public static TikaParser indexingParser(boolean enabled, boolean embedded, Path workspace) {
    return indexingParser(enabled, embedded, workspace, System.getenv().getOrDefault("OCR_BIN", ""));
  }

  public static TikaParser indexingParser(boolean enabled, boolean embedded, Path workspace,
      String executableDirectory) {
    var config = settings(enabled);
    when(config.getString("pdf.ocr.tesseractPath", "")).thenReturn(executableDirectory);
    when(config.getBoolean("pdf.ocr.embeddedImages.enabled", false)).thenReturn(embedded);
    when(config.getInteger("pdf.ocr.maxPages", 20)).thenReturn(20);
    when(config.getInteger("pdf.ocr.timeoutSeconds", 120)).thenReturn(120);
    when(config.getString("pdf.ocr.languages", "fra")).thenReturn("fra+eng");
    var ocr = new DocumentTextExtractionService(config, workspace == null ? new PdfOcrCache() :
        new PdfOcrCache(() -> workspace));
    return new TikaParser(ocr);
  }

  public static void mixedFile(Path path, String nativeText) throws Exception {
    try (var doc = new PDDocument()) {
      page(doc, nativeText, null);
      page(doc, "", "Coralline");
      doc.save(path.toFile());
    }
  }

  @Test
  void storageFailureBeforeParsingFallsBackToNativeText() throws Exception {
    var cache = new PdfOcrCache(() -> {
      throw new SecurityException("workspace inaccessible");
    });
    String text = extract(new DocumentTextExtractionService(settings(true), cache));
    assertTrue(text.contains("Natif"));
    assertTrue(text.contains("Dernier"));
  }

  @Test
  void cacheWaitTimeoutStillIndexesNativeText() throws Exception {
    var cache = mock(PdfOcrCache.class);
    String text = extract(new DocumentTextExtractionService(settings(true), cache));
    assertTrue(text.contains("Dernier"));
    verify(cache).get(any(), any(), any());
  }

  public static void scannedFile(Path path, String reference) throws Exception {
    try (var doc = new PDDocument()) {
      page(doc, "", reference);
      doc.save(path.toFile());
    }
  }

  @Test
  void embeddedImagesAreOptionalAndRepeatedPixelsAreOnlyReadOnce() throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    var file = directory.resolve("illustrated.pdf");
    try (var doc = new PDDocument()) {
      page(doc, "Livraison", "Livraison Coralline");
      page(doc, "Autre texte", "Livraison Coralline");
      doc.save(file.toFile());
    }
    var config = settings(true);
    when(config.getInteger("pdf.ocr.maxPages", 20)).thenReturn(1);
    assertFalse(read(config, file).contains("Coralline"));
    when(config.getBoolean("pdf.ocr.embeddedImages.enabled", false)).thenReturn(true);
    var result = read(config, file);
    assertEquals(2, result.split("Coralline", -1).length - 1, result);
    assertEquals(3, result.split("Livraison", -1).length - 1, result);
    assertTrue(result.contains("Autre texte"));
  }

  private String read(SettingBundle config, Path file) throws Exception {
    try (var reader = new DocumentTextExtractionService(config).read(file.toFile(), new Metadata(), "illustrated")) {
      var writer = new StringWriter();
      reader.transferTo(writer);
      return writer.toString();
    }
  }

  @Test
  void scansHavePriorityOverIllustrations() throws Exception {
    assumeTrue(System.getenv("OCR_BIN") != null && System.getenv("OCR_DATA") != null);
    var config = settings(true);
    when(config.getBoolean("pdf.ocr.embeddedImages.enabled", false)).thenReturn(true);
    assertTrue(extract(config).contains("Livraison"));
  }

  @Test
  void smallPicturesAndHiddenPixelsAreNotIndexed() throws Exception {
    try (var doc = new PDDocument()) {
      page(doc, "Native", "Confidentiel");
      var sheet = doc.getPage(0);
      try (var stream = new PDPageContentStream(doc, sheet,
          PDPageContentStream.AppendMode.APPEND, true, true)) {
        stream.setNonStrokingColor(Color.WHITE);
        stream.addRect(40, 390, 520, 145);
        stream.fill();
        var icon = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        stream.drawImage(LosslessFactory.createFromImage(doc, icon), 50, 100, 100, 100);
      }
      var images = new EmbeddedImageRenderer(doc).images(0, 2);
      assertEquals(1, images.size());
      var visible = images.getFirst();
      assertTrue(java.util.Arrays.stream(visible.getRGB(0, 0, visible.getWidth(),
          visible.getHeight(), null, 0, visible.getWidth())).allMatch(pixel -> pixel == -1));
    }
  }
}
