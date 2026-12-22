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
package org.silverpeas.core.search;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.index.indexing.model.IndexEntryKey;
import org.silverpeas.core.index.search.PlainSearchResult;
import org.silverpeas.core.index.search.SearchEngine;
import org.silverpeas.core.index.search.SearchEnginePropertiesManager;
import org.silverpeas.core.index.search.SearchEngineProvider;
import org.silverpeas.core.index.search.SearchQueryProcessor;
import org.silverpeas.core.index.search.model.MatchingIndexEntry;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.index.search.model.SearchResult;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
class SearchServiceTest {
  @Test
  void intersectsTaxonomyWithoutWideningScopeOrLosingRelevance() throws Exception {
    var service = new SearchService();
    service.taxonomySearchProcessor = mock(SearchQueryProcessor.class);
    var query = new QueryDescription("voyage");
    query.addComponent("quickinfo1");
    query.setSearchingUser("7");
    query.setTaxonomyPosition("1=2");
    var first = entry("quickinfo1", "1");
    var second = entry("quickinfo1", "2");
    var outside = entry("quickinfo1", "3");
    var taxonomy = List.of(SearchResult.fromIndexEntry(second), SearchResult.fromIndexEntry(first),
        SearchResult.fromIndexEntry(entry("quickinfo2", "4")));
    when(service.taxonomySearchProcessor.process(query, null)).thenReturn(taxonomy);
    try (var provider = mockStatic(SearchEngineProvider.class);
         var settings = mockStatic(SearchEnginePropertiesManager.class)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      var engine = mock(SearchEngine.class);
      provider.when(SearchEngineProvider::getSearchEngine).thenReturn(engine);
      when(engine.searchContributions(query, taxonomy)).thenReturn(
          new PlainSearchResult(List.of(), List.of(first, outside, second)));
      var results = service.search(query);
      assertEquals(List.of("1", "2"), results.stream().map(SearchResult::getId).toList());
      assertEquals(Set.of("quickinfo1"), query.getWhereToSearch());
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(false);
      assertEquals(List.of("2", "1"), service.search(query).stream().map(SearchResult::getId).toList());
      when(service.taxonomySearchProcessor.process(query, null)).thenReturn(List.of());
      assertEquals(List.of(), service.search(query));
      verify(engine, times(2)).searchContributions(query, taxonomy);
      verifyNoMoreInteractions(engine);
    }
  }

  private MatchingIndexEntry entry(String app, String id) {
    var entry = new MatchingIndexEntry(new IndexEntryKey(app, "Publication", id));
    entry.setTitle("Mission");
    return entry;
  }
}
