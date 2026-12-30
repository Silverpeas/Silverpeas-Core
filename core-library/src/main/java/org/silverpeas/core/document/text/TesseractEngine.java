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

import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.apache.tika.config.TikaTaskTimeout;
import org.apache.tika.exception.TikaConfigException;
import org.apache.tika.io.TemporaryResources;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.ocr.TesseractOCRParser;
import org.apache.tika.sax.BodyContentHandler;
import org.silverpeas.core.document.text.DocumentTextExtractionService.Budget;
import org.silverpeas.kernel.logging.SilverLogger;

// Delay Tesseract initialization until a page or a visible image actually needs OCR.
final class TesseractEngine {
  private final Budget budget;
  private TesseractOCRParser parser;
  boolean unavailable;
  private final TesseractCircuitBreaker breaker;

  private final PdfPages pageData;

  TesseractEngine(Budget budget, PdfPages pageData, TesseractCircuitBreaker breaker) {
    this.breaker = breaker;
    this.pageData = pageData;
    this.budget = budget;
  }

  private TesseractOCRParser initialize() throws TikaConfigException {
    var engine = new TesseractOCRParser();
    engine.setTesseractPath(pageData.binary);
    engine.setTessdataPath(pageData.models);
    engine.setLanguage(pageData.languages);
    if (!engine.hasTesseract()) {
      SilverLogger.getLogger(this).warn("PDF {0}: Tesseract unavailable", budget.key());
      return null;
    }
    engine.setPreloadLangs(true);
    long remaining = TimeUnit.NANOSECONDS.toSeconds(budget.deadline() - System.nanoTime());
    engine.setTimeout((int) Math.max(1, remaining));
    try {
      engine.initialize(Map.of());
      return engine;
    } catch (TikaConfigException e) {
      SilverLogger.getLogger(this).warn("PDF {0}: check Tesseract models for {1}", budget.key(),
          engine.getLanguage());
      return null;
    }
  }

  String read(BufferedImage image) throws Exception {
    try {
      String result = recognizeImage(image, budget.deadline());
      if (result == null) {
        unavailable = true;
        return "";
      }
      return result;
    } catch (Exception e) {
      unavailable = parser == null || breaker.suspended();
      throw e;
    }
  }

  String parse(TikaInputStream stream, BodyContentHandler result, ParseContext context)
      throws Exception {
    return breaker.execute(() -> {
      if (parser == null) {
        parser = initialize();
        if (parser == null) {
          return null;
        }
      }
      parser.parse(stream, result, new Metadata(), context);
      return result.toString();
    });
  }

  private String recognizeImage(BufferedImage image, long deadline)
      throws Exception {
    try (var resources = new TemporaryResources()) {
      var png = resources.createTempFile(".png");
      ImageIO.write(image, "png", png.toFile());
      long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
      if (remaining <= 0) {
        throw new java.util.concurrent.TimeoutException();
      }
      var context = new ParseContext();
      context.set(TikaTaskTimeout.class, new TikaTaskTimeout(remaining));
      var result = new BodyContentHandler(-1);
      try (var stream = TikaInputStream.get(png)) {
        return parse(stream, result, context);
      }
    }
  }
}
