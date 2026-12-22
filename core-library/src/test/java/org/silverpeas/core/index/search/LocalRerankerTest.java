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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.bundle.SettingBundle;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@EnableSilverTestEnv(context = JEETestContext.class)
public class LocalRerankerTest {
  private static final String QUESTION = "Comment me faire rembourser un déplacement professionnel ?";
  private static final List<String> DOCUMENTS = List.of("Changer son mot de passe de messagerie",
      "Saisir une note de frais et joindre ses justificatifs après une mission");

  public static LocalReranker openTestModel() {
    return new LocalReranker(() -> Path.of(System.getProperty("reranker.test.directory")));
  }

  @Test
  void configurationRequiresHybridSearchAndBoundsCpuWork() {
    var bundle = mock(SettingBundle.class);
    try (var locator = mockStatic(ResourceLocator.class)) {
      locator.when(() -> ResourceLocator.getSettingBundle(
          "org.silverpeas.index.search.searchEngineSettings")).thenReturn(bundle);
      when(bundle.getBoolean("search.hybrid.reranking.enabled", false)).thenReturn(true);
      assertEquals(0, SearchEnginePropertiesManager.rerankingLimit());
      when(bundle.getBoolean("search.hybrid.enabled", false)).thenReturn(true);
      when(bundle.getInteger("search.hybrid.reranking.maxResults", 10)).thenReturn(10, -1, 200);
      assertEquals(10, SearchEnginePropertiesManager.rerankingLimit());
      assertEquals(0, SearchEnginePropertiesManager.rerankingLimit());
      assertEquals(50, SearchEnginePropertiesManager.rerankingLimit());
      when(bundle.getString("search.hybrid.reranking.minScore", ""))
          .thenReturn("", "bad", "NaN", "-3.5");
      for (int i = 0; i < 3; i++) {
        assertEquals(Float.NEGATIVE_INFINITY, SearchEnginePropertiesManager.rerankingMinimumScore());
      }
      assertEquals(-3.5f, SearchEnginePropertiesManager.rerankingMinimumScore());
    }
  }

  @Test
  @EnabledIfSystemProperty(named = "reranker.test.directory", matches = ".+")
  void retriesOnDemandAfterOneMinute(@TempDir Path empty) {
    var now = new AtomicLong();
    var attempts = new AtomicLong();
    try (var service = new LocalReranker(() ->
        attempts.incrementAndGet() == 1 ? empty : Path.of(System.getProperty("reranker.test.directory")),
        now::get)) {
      assertTrue(service.score(QUESTION, DOCUMENTS).isEmpty());
      now.set(TimeUnit.SECONDS.toNanos(60) - 1);
      assertTrue(service.score(QUESTION, DOCUMENTS).isEmpty());
      assertEquals(1, attempts.get());
      now.incrementAndGet();
      assertTrue(service.score(QUESTION, DOCUMENTS).isPresent());
      assertTrue(service.score(QUESTION, DOCUMENTS).isPresent());
      assertEquals(2, attempts.get());
    }
  }

  @Test
  void missingModelDoesNotReturnPartialScores(@TempDir Path empty) {
    try (var reranker = new LocalReranker(() -> empty)) {
      assertTrue(reranker.score(QUESTION, DOCUMENTS).isEmpty());
      assertTrue(reranker.score(QUESTION, DOCUMENTS).isEmpty());
    }
  }

  @Test
  @EnabledIfSystemProperty(named = "reranker.test.directory", matches = ".+")
  void ranksFrenchExpenseProcedureAboveUnrelatedResult() {
    try (var reranker = openTestModel()) {
      var scores = reranker.score(QUESTION, DOCUMENTS).orElseThrow();
      assertEquals(2, scores.length);
      assertTrue(scores[1] > scores[0]);
      assertTrue(reranker.score(QUESTION, List.of("mission ".repeat(1000), "agenda")).isPresent());
    }
  }
}
