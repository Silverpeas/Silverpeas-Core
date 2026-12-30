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

import org.silverpeas.core.annotation.Service;
import jakarta.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.ParsingReader;
import org.apache.tika.parser.pdf.PDFParser;
import org.apache.tika.parser.pdf.PDFParserConfig;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.logging.SilverLogger;

/** Local PDF extraction for trusted callers. Authorize the source document before calling. */
@Service
public class DocumentTextExtractionService {
  private final SettingBundle settings;
  private final Semaphore slots;
  private final int maxPages;
  private final long timeout;

  @Inject
  private PdfOcrCache cache;

  public DocumentTextExtractionService() {
    this(ResourceLocator.getSettingBundle("org.silverpeas.document.text.DocumentText"), null);
  }

  private final TesseractCircuitBreaker breaker;

  DocumentTextExtractionService(SettingBundle settings) {
    this(settings, new PdfOcrCache());
  }

  DocumentTextExtractionService(SettingBundle settings, PdfOcrCache cache) {
    this(settings, cache, System::nanoTime);
  }

  DocumentTextExtractionService(SettingBundle settings, PdfOcrCache cache, java.util.function.LongSupplier clock) {
    this.cache = cache;
    breaker = new TesseractCircuitBreaker(settings.getInteger("pdf.ocr.failureThreshold", 3),
        settings.getInteger("pdf.ocr.retryDelaySeconds", 60), clock);
    this.settings = settings;
    slots = new Semaphore(Math.max(1, settings.getInteger("pdf.ocr.maxConcurrent", 1)), true);
    maxPages = Math.max(1, settings.getInteger("pdf.ocr.maxPages", 20));
    timeout = TimeUnit.SECONDS.toNanos(Math.max(1, settings.getInteger("pdf.ocr.timeoutSeconds", 120)));
  }

  /** Extract native and OCR text, reusing the validated persistent representation when available. */
  public DocumentText extract(File file) throws IOException {
    if (!settings.getBoolean("pdf.ocr.enabled", false)) {
      throw new IllegalStateException("PDF OCR disabled");
    }
    var text = new PdfPages(maxPages);
    text.embedded = settings.getBoolean("pdf.ocr.embeddedImages.enabled", false);
    try {
      String content = readWithOcr(file, new Metadata(), "extraction", new PDFParser(),
          nativeContext(), text);
      if (content == null || text.nativeFailed) {
        throw new IOException("PDF extraction unavailable");
      }
      return DocumentText.parse(content, !text.attempted || text.complete);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("PDF extraction interrupted", e);
    }
  }

  private static ParseContext nativeContext() {
    var config = new PDFParserConfig();
    config.setOcrStrategy(PDFParserConfig.OCR_STRATEGY.NO_OCR);
    var context = new ParseContext();
    context.set(PDFParserConfig.class, config);
    return context;
  }

  public Reader read(File file, Metadata metadata, String key) throws IOException {
    var context = nativeContext();
    var parser = new PDFParser();
    if (key == null) {
      return new ParsingReader(parser, TikaInputStream.get(file.toPath()), metadata, context);
    }
    // Lucene consumes readers after the attachment has been added to the document.
    // Finish parsing here so a broken PDF cannot abort the whole write later.
    boolean enabled = settings.getBoolean("pdf.ocr.enabled", false);
    var text = new PdfPages(enabled ? maxPages : 0);
    try {
      if (enabled) {
        text.embedded = settings.getBoolean("pdf.ocr.embeddedImages.enabled", false);
        var result = readWithOcr(file, metadata, key, parser, context, text);
        if (result != null) {
          return DocumentText.indexReader(result);
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      SilverLogger.getLogger(this).warn("PDF {0}: OCR interrupted", key);
      return text.nativeReader();
    } catch (IOException | RuntimeException e) {
      SilverLogger.getLogger(this).warn("PDF {0}: OCR or storage unavailable ({1})", key, e.getClass().getName());
    }
    if (!text.attempted) {
      parseNative(file, metadata, key, parser, context, text);
    }
    return text.nativeReader();
  }

  private boolean parseNative(File file, Metadata metadata, String key, PDFParser parser,
      ParseContext context, PdfPages text) {
    text.attempted = true;
    try (var input = TikaInputStream.get(file.toPath())) {
      parser.parse(input, text, metadata, context);
      return true;
    } catch (Exception e) {
      text.nativeFailed = true;
      SilverLogger.getLogger(this).warn("PDF {0}: native extraction failed ({1})", key, e.getClass().getName());
      return false;
    }
  }

  private String readWithOcr(File file, Metadata metadata, String key, PDFParser parser,
      ParseContext context, PdfPages text) throws IOException, InterruptedException {
    long deadline = System.nanoTime() + timeout;
    int capacity = settings.getInteger("pdf.ocr.cache.maxMiB", 32);
    text.languages = settings.getString("pdf.ocr.languages", "fra");
    text.binary = settings.getString("pdf.ocr.tesseractPath", "");
    text.models = settings.getString("pdf.ocr.tessdataPath", "");
    var options = List.of("pages-v2", text.languages, text.binary, text.models, String.valueOf(text.embedded),
        String.valueOf(maxPages), settings.getString("pdf.ocr.cache.revision", "1"));
    var policy = new PdfOcrCache.Settings(options, capacity * 1024L * 1024L, timeout);
    var result = cache.get(file.toPath(), policy, () -> {
      if (!parseNative(file, metadata, key, parser, context, text)) {
        return null;
      }
      if (text.scans.isEmpty() && text.nativePages.isEmpty()) {
        text.complete = true;
        return text.structured();
      }
      recognize(file, text, new Budget(key, deadline));
      return text.complete ? text.structured() : null;
    });
    if (result == null && !text.attempted) {
      SilverLogger.getLogger(this).warn("PDF {0}: OCR cache wait timeout", key);
      return null;
    }
    return result != null ? result : text.structured();
  }

  private void recognize(File file, PdfPages text, Budget budget) {
    if (breaker.suspended()) {
      return;
    }
    String key = budget.key();
    try {
      if (!slots.tryAcquire(budget.deadline() - System.nanoTime(), TimeUnit.NANOSECONDS)) {
        SilverLogger.getLogger(this).warn("PDF {0}: OCR queue timeout", key);
        return;
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      SilverLogger.getLogger(this).warn("PDF {0}: OCR interrupted", key);
      return;
    }
    try (var pdf = Loader.loadPDF(file)) {
      if (pdf.isEncrypted() || !pdf.getCurrentAccessPermission().canExtractContent()) {
        SilverLogger.getLogger(this).warn("PDF {0}: protected, skipping OCR", key);
        return;
      }
      var engine = new TesseractEngine(budget, text, breaker);
      processPages(pdf, engine, text, budget);
      if (!text.nativePages.isEmpty() && !engine.unavailable) {
        processImages(pdf, engine, text, budget);
      }
      text.complete = !engine.unavailable && !text.failed && !text.truncated &&
          !Thread.currentThread().isInterrupted() && budget.deadline() - System.nanoTime() > 0;
    } catch (Exception e) {
      SilverLogger.getLogger(this).warn("PDF {0}: OCR setup failed ({1})", key, e.getClass().getSimpleName());
    } finally {
      slots.release();
    }
  }

  record Budget(String key, long deadline) {
    boolean active() {
      if (deadline - System.nanoTime() <= 0 || Thread.currentThread().isInterrupted()) {
        SilverLogger.getLogger(this).warn("PDF {0}: OCR timeout or interruption", key);
        return false;
      }
      return true;
    }
  }

  private void processPages(PDDocument pdf, TesseractEngine engine, PdfPages text, Budget budget) {
    String key = budget.key();
    for (int page : text.scans) {
      if (engine.unavailable || !budget.active()) {
        return;
      }
      try {
        text.addOcr(page, recognizePage(engine, pdf, page));
      } catch (Exception e) {
        text.failed = true;
        if (budget.deadline() - System.nanoTime() <= 0) {
          SilverLogger.getLogger(this).warn("PDF {0}: OCR timeout on page {1}", key, page + 1);
          break;
        }
        SilverLogger.getLogger(this).warn("PDF {0}: OCR page {1} failed ({2})", key, page + 1,
            e.getClass().getSimpleName());
      }
    }
    if (text.truncated) {
      SilverLogger.getLogger(this).warn("PDF {0}: OCR page limit reached", key);
    }
  }

  private void processImages(PDDocument pdf, TesseractEngine engine, PdfPages text, Budget budget) {
    var renderer = new EmbeddedImageRenderer(pdf);
    var images = new ImageTranscriptions(maxPages - text.scans.size());
    for (int page : text.nativePages) {
      if (text.truncated || engine.unavailable || !budget.active()) {
        return;
      }
      images.processPage(pdf, renderer, page, engine, text, budget);
    }
  }

  private static final class ImageTranscriptions {
    private final Map<String, String> transcriptions = new HashMap<>();
    private int remainingPages;
    private int lastPage = -1;

    private ImageTranscriptions(int remainingPages) {
      this.remainingPages = remainingPages;
    }

    private boolean reservePage(int page) {
      if (page == lastPage) {
        return true;
      }
      if (remainingPages == 0) {
        return false;
      }
      remainingPages--;
      lastPage = page;
      return true;
    }

    private void processPage(PDDocument pdf, EmbeddedImageRenderer renderer, int page,
        TesseractEngine engine, PdfPages text, Budget budget) {
      try {
        var box = pdf.getPage(page).getCropBox();
        float scale = Math.min(3f, 4500f / Math.max(box.getWidth(), box.getHeight()));
        for (var image : renderer.images(page, scale)) {
          if (engine.unavailable || !budget.active()) {
            return;
          }
          String id = renderer.fingerprint(image);
          String recognized = transcriptions.get(id);
          if (recognized == null) {
            if (!reservePage(page)) {
              text.truncated = true;
              SilverLogger.getLogger(this).warn("PDF {0}: OCR page limit reached", budget.key());
              return;
            }
            recognized = engine.read(image);
            transcriptions.put(id, recognized);
          }
          text.addOcr(page, recognized);
        }
      } catch (Exception e) {
        text.failed = true;
        SilverLogger.getLogger(this).warn("PDF {0}: embedded OCR page {1} failed ({2})", budget.key(),
            page + 1, e.getClass().getSimpleName());
      }
    }
  }

  private String recognizePage(TesseractEngine engine, PDDocument pdf, int page)
      throws Exception {
    var box = pdf.getPage(page).getCropBox();
    float scale = Math.min(300f / 72, 4500f / Math.max(box.getWidth(), box.getHeight()));
    var renderer = new PDFRenderer(pdf);
    renderer.setSubsamplingAllowed(true);
    var image = renderer.renderImage(page, scale, ImageType.GRAY);
    try {
      return engine.read(image);
    } finally {
      image.flush();
    }
  }
}
