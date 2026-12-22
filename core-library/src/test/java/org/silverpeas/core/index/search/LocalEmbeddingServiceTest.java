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
package org.silverpeas.core.index.search;

import org.apache.lucene.util.VectorUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnableSilverTestEnv(context = JEETestContext.class)
public class LocalEmbeddingServiceTest {

  public static LocalEmbeddingService openTestModel() {
    return new LocalEmbeddingService(() -> true,
        () -> Path.of(System.getProperty("e5.test.directory")));
  }

  @Test
  void disabledByDefault() {
    try (var service = new LocalEmbeddingService()) {
      assertTrue(service.embedQuery("notes de frais").isEmpty());
      assertTrue(service.embedPassage("mission").isEmpty());
    }
  }

  @Test
  @EnabledIfSystemProperty(named = "e5.test.directory", matches = ".+")
  void retriesOnDemandAfterOneMinute(@TempDir Path empty) {
    var now = new AtomicLong();
    var attempts = new AtomicLong();
    try (var service = new LocalEmbeddingService(() -> true, () ->
        attempts.incrementAndGet() == 1 ? empty : Path.of(System.getProperty("e5.test.directory")),
        now::get)) {
      assertTrue(service.embedQuery("mission").isEmpty());
      now.set(TimeUnit.SECONDS.toNanos(60) - 1);
      assertTrue(service.embedQuery("mission").isEmpty());
      assertEquals(1, attempts.get());
      now.incrementAndGet();
      assertTrue(service.embedQuery("mission").isPresent());
      assertTrue(service.embedQuery("mission").isPresent());
      assertEquals(2, attempts.get());
    }
  }

  @Test
  void missingModelAllowsLexicalFallback(@TempDir Path empty) {
    try (var service = new LocalEmbeddingService(() -> true, () -> empty)) {
      assertTrue(service.embedQuery("mission").isEmpty());
      assertTrue(service.embedPassage("mission").isEmpty());
    }
  }

  @Test
  void poolingIgnoresPaddingAndNormalizes() {
    float[][] tokens = {{3, 0}, {0, 4}, {100, 100}};
    assertArrayEquals(new float[]{0.6f, 0.8f},
        E5Model.pool(tokens, new long[]{1, 1, 0}), 0.00001f);
  }

  @Test
  @EnabledIfSystemProperty(named = "e5.test.directory", matches = ".+")
  void ranksFrenchTravelExpensesAboveUnrelatedText() {
    try (var service = openTestModel()) {
      assertTrue(service.embedQuery("  ").isEmpty());
      assertTrue(service.embedPassage(null).isEmpty());
      var query = service.embedQuery(
          "Comment me faire rembourser un déplacement professionnel ?").orElseThrow();
      assertArrayEquals(query, service.embedQuery(
          "Comment me faire rembourser un déplacement professionnel").orElseThrow(), 0.00001f);
      assertTrue(service.embedQuery(" ? ").isEmpty());
      var travel = service.embedPassage(
          "Saisir une note de frais après une mission et joindre ses justificatifs.").orElseThrow();
      var other = service.embedPassage("Changer le mot de passe de sa messagerie.").orElseThrow();
      assertEquals(384, query.length);
      assertEquals(1f, VectorUtil.dotProduct(query, query), 0.0001f);
      assertTrue(VectorUtil.dotProduct(query, travel) > VectorUtil.dotProduct(query, other));
      var start = "mission ".repeat(1000);
      var first = service.embedPassage(start).orElseThrow();
      var extended = service.embedPassage(start + "messagerie ".repeat(1000)).orElseThrow();
      assertEquals(1f, VectorUtil.dotProduct(extended, extended), 0.0001f);
      assertTrue(VectorUtil.dotProduct(first, extended) < 0.999f);
    }
  }
}
