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
import org.silverpeas.core.index.indexing.model.IndexEntryKey;
import org.silverpeas.core.index.search.model.IndexSearcher;
import org.silverpeas.core.index.search.model.MatchingIndexEntry;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class ProgressiveRankingTest {
  private final AtomicLong clock = new AtomicLong();
  private final ProgressiveRanking cache = new ProgressiveRanking(clock::get);
  private final LocalReranker model = mock(LocalReranker.class);
  private final QueryDescription request = new QueryDescription("voyage");

  private List<String> rank(String title) {
    var entries = new ArrayList<MatchingIndexEntry>();
    for (String id : List.of("1", "2")) {
      var entry = new MatchingIndexEntry(new IndexEntryKey("kmelia1", "Publication", id));
      entry.setTitle(id.equals("1") ? title : "billet");
      entries.add(entry);
    }
    var options = new ProgressiveRanking.Options(Set.of("kmelia1"), 1, 15,
        SearchEnginePropertiesManager.rerankingMinimumScore());
    cache.rank(request, entries, List.of(), model, options);
    return entries.stream().map(MatchingIndexEntry::getObjectId).toList();
  }

  @Test
  void expandingTheSearchWindowRespectsTheLimitWithoutOverflow() {
    assertEquals(100, new IndexSearcher.SearchWindow(50, 150).nextLimit());
    assertEquals(150, new IndexSearcher.SearchWindow(100, 150).nextLimit());
    assertEquals(Integer.MAX_VALUE,
        new IndexSearcher.SearchWindow(1_500_000_000, Integer.MAX_VALUE).nextLimit());
  }

  @Test
  void textChecksFollowTheScoreThreshold() {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      request.setQuery("RH-042");
      request.setSearchingUser("7");
      when(model.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{2}));
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore)
          .thenReturn(Float.NEGATIVE_INFINITY);
      assertEquals(List.of("1"), rank("train"));
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      assertTrue(rank("train").isEmpty());
    }
  }

  @Test
  void expiresAndSeparatesUsersAndRevisedText() {
    when(model.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{2}));
    request.setSearchingUser("7");
    assertEquals(List.of("1"), rank("train"));
    var cursor = request.getNextRerankingCursor();
    request.setSearchingUser("8");
    request.setRerankingCursor(cursor);
    assertEquals(List.of("1"), rank("train"));
    assertTrue(request.isRerankingRestarted());
    request.setSearchingUser("7");
    assertEquals(List.of("1"), rank("nouveau"));
    assertTrue(request.isRerankingRestarted());
    clock.set(TimeUnit.HOURS.toNanos(2));
    assertEquals(List.of("1"), rank("train"));
    assertTrue(request.isRerankingRestarted());
    verify(model, times(4)).score(anyString(), anyList());
  }

  @Test
  void continuationFailureKeepsOnlyValidatedHitsAndCanBeRetried() {
    when(model.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{2}))
        .thenReturn(Optional.empty()).thenReturn(Optional.of(new float[]{5}));
    assertEquals(List.of("1"), rank("train"));
    request.setRerankingCursor(request.getNextRerankingCursor());
    assertEquals(List.of("1"), rank("train"));
    assertEquals(List.of("1", "2"), rank("train"));
    assertNull(request.getNextRerankingCursor());
  }
}
