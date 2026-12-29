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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class PdfOcrCacheTest {
  @TempDir
  Path root;
  private final PdfOcrCache cache = new PdfOcrCache(() -> root.resolve("workspaces"));
  private Path source;

  @org.junit.jupiter.api.BeforeEach
  void prepare() throws Exception {
    source = Files.createDirectories(root.resolve("workspaces/doc"));
  }

  private final AtomicInteger runs = new AtomicInteger();
  private final Supplier<String> extract = () -> "v" + runs.incrementAndGet();
  private final PdfOcrCache.Settings policy = policy("fra", 8);

  private PdfOcrCache.Settings policy(String language, long bytes) {
    return new PdfOcrCache.Settings(List.of(language), bytes, TimeUnit.SECONDS.toNanos(5));
  }

  @Test
  void onlyAmbiguousLegacyTextRequiresAnotherExtraction() throws Exception {
    var file = Files.createFile(source.resolve("file"));
    var settings = policy("pages-v2", 1024);
    String legacy = "--- PAGE 1 ---\n\n[Texte natif]\nTitle\n\n[Texte OCR]\n\n";
    String ambiguous = legacy + "\n[Texte OCR]\nExtra\n";
    assertEquals(ambiguous, cache.get(file, settings, () -> ambiguous));
    assertEquals(legacy, cache.get(file, settings, () -> legacy));
    assertEquals(legacy, cache.get(file, settings, () -> fail("Valid text must be reused")));
  }

  @Test
  void movingVersionsAndLanguagesPreservesValidatedText() throws Exception {
    var file = Files.createDirectories(source.resolve("v1/fr")).resolve("file");
    Files.writeString(file, "first");
    assertEquals("v1", cache.get(file, policy, extract));
    var other = source.resolveSibling("other");
    Files.move(source, other);
    cache.move(source, other);
    assertFalse(Files.exists(root.resolve("derived-text/doc")));
    assertEquals("v1", cache.get(other.resolve("v1/fr/file"), policy, extract));
    var version = other.resolve("v2");
    Files.move(other.resolve("v1"), version);
    cache.move(other.resolve("v1"), version);
    assertEquals("v1", cache.get(version.resolve("fr/file"), policy, extract));
    assertEquals(1, runs.get());
    Files.writeString(version.resolve("fr/file"), "changed");
    assertEquals("v2", cache.get(version.resolve("fr/file"), policy, extract));
  }

  @Test
  void contentSettingsAndDeletionInvalidateResults() throws Exception {
    var file = Files.writeString(source.resolve("file"), "first");
    assertEquals("v1", cache.get(file, policy, extract));
    assertEquals("v1", cache.get(file, policy, extract));
    Files.writeString(file, "other");
    assertEquals("v2", cache.get(file, policy, extract));
    var other = policy("eng", 8);
    assertEquals("v3", cache.get(file, other, extract));
    cache.invalidate(source);
    assertEquals("v4", cache.get(file, other, extract));
  }

  @Test
  void incompleteAndOversizedResultsAreNotRetained() throws Exception {
    var file = Files.createFile(source.resolve("file"));
    assertNull(cache.get(file, policy, () -> null));
    assertEquals("oversized", cache.get(file, policy, () -> "oversized"));
    assertEquals("v1", cache.get(file, policy, extract));
    assertEquals("v2", cache.get(file, policy("fra", 0), extract));
    assertEquals("v3", cache.get(file, policy("fra", 0), extract));
  }

  @Test
  void survivesRestartAndRejectsCorruptText() throws Exception {
    var file = Files.createFile(source.resolve("file"));
    assertEquals("v1", cache.get(file, policy, extract));
    var restarted = new PdfOcrCache(() -> root.resolve("workspaces"));
    assertEquals("v1", restarted.get(file, policy, extract));
    var text = root.resolve("derived-text/doc/file/content.txt");
    Files.writeString(text, "xx");
    assertEquals("v2", restarted.get(file, policy, extract));
    restarted.invalidate(source);
    assertFalse(Files.exists(text));
  }

  @Test
  void concurrentReadersOnlyRunOneExtraction() throws Exception {
    var file = Files.createFile(source.resolve("file"));
    try (var pool = Executors.newFixedThreadPool(2)) {
      var first = pool.submit(() -> cache.get(file, policy, extract));
      var second = pool.submit(() -> cache.get(file, policy, extract));
      assertEquals("v1", first.get());
      assertEquals("v1", second.get());
    }
  }

  @Test
  void invalidationDuringExtractionPreventsReinsertion() throws Exception {
    var file = Files.createFile(source.resolve("file"));
    cache.get(file, policy, () -> {
      cache.invalidate(source);
      return "old";
    });
    assertEquals("v1", cache.get(file, policy, extract));
  }
}
