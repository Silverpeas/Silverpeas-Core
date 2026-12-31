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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.admin.domain.model.DomainProperties;
import org.silverpeas.core.admin.service.OrganizationController;
import org.silverpeas.core.admin.user.UserIndexation;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.index.indexing.IndexFileManager;
import org.silverpeas.core.index.indexing.IndexingLogger;
import org.silverpeas.core.index.indexing.parser.ParserManager;
import org.silverpeas.core.index.search.LocalEmbeddingService;
import org.silverpeas.core.index.search.LocalReranker;
import org.silverpeas.core.index.search.LocalRerankerTest;
import org.silverpeas.core.index.search.LocalEmbeddingServiceTest;
import org.silverpeas.core.index.search.SearchEnginePropertiesManager;
import org.silverpeas.core.index.search.SimpleSearchEngine;
import org.silverpeas.core.index.search.model.*;
import org.silverpeas.core.security.authorization.AccessControlOperation;
import org.silverpeas.core.security.authorization.ComponentAuthorization;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.kernel.test.annotations.TestManagedBeans;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@EnableSilverTestEnv(context = JEETestContext.class)
@TestManagedBeans({IndexManager.class, IndexSearcher.class, SimpleSearchEngine.class})
class HybridSearchTest {
  @TestManagedMock
  private ParserManager parser;
  @TestManagedMock
  private OrganizationController organization;
  @TestManagedMock
  private LocalEmbeddingService embeddings;
  @TestManagedMock
  private DidYouMeanSearcher spelling;
  @TestManagedMock
  private LocalReranker reranker;

  private static final String APP = "quickinfo1";
  private final LocalDate today = LocalDate.now();
  private final QueryDescription query = new QueryDescription("voyage");
  private final Set<String> denied = new HashSet<>();
  private SimpleSearchEngine engine;

  @BeforeEach
  void setup(@TempDir Path root) {
    new IndexingLogger().init();
    IndexFileManager.configure(root + File.separator);
    engine = ServiceProvider.getService(SimpleSearchEngine.class);
    query.addComponent(APP);
    query.setSearchingUser("7");
    when(organization.getAvailCompoIds("7")).thenReturn(new String[]{APP});
    when(organization.getAvailCompoIds("8")).thenReturn(new String[]{"other2"});
    when(embeddings.embedQuery("voyage")).thenReturn(Optional.of(vector(0)));
    when(embeddings.embedPassage(anyString())).thenAnswer(call ->
        Optional.of(vector("mission".equals(call.getArgument(0)) ? 1 : 0)));
  }

  private static float[] vector(int position) {
    var values = new float[384];
    values[position] = 1;
    return values;
  }

  private void add(String id, String title, LocalDate created, LocalDate end) {
    add(id, title, created, end, null);
  }

  private void add(String id, String title, LocalDate created, LocalDate end, String preview) {
    var entry = new FullIndexEntry(new IndexEntryKey(APP, "Publication", id));
    if (preview != null) {
      entry.setPreview(preview);
    }
    entry.setTitle(title);
    entry.setCreationDate(created);
    entry.setLastModificationDate(created);
    entry.setCreationUser("0");
    if (end != null) {
      entry.setEndDate(end);
    }
    IndexManager.get().addIndexEntry(entry);
  }

  private List<String> search(List<SearchResult> taxonomy) throws Exception {
    IndexManager.get().flush();
    try (var auth = mockStatic(ComponentAuthorization.class)) {
      auth.when(ComponentAuthorization::getAll).thenReturn(Set.of(new Rules()));
      return engine.searchContributions(query, taxonomy).getEntries().stream()
          .map(MatchingIndexEntry::getObjectId).toList();
    }
  }

  @Test
  void appliesTaxonomyDatesVisibilityAndCurrentPermissionsBeforeRanking() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      add("1", "voyage", today, null);
      add("2", "mission", today, null);
      add("3", "voyage", today.minusMonths(2), null);
      add("4", "voyage", today, today.minusDays(1));
      add("5", "voyage", today, null);
      add("6", "voyage", today, null);
      query.setRequestedCreatedAfter(today.minusWeeks(1));
      query.setTaxonomyPosition("1=2");
      var taxonomy = Stream.of("2", "3", "4", "5", "1").map(this::classified).toList();
      denied.add("5");
      assertEquals(List.of("1", "2"), search(taxonomy));
      verifyNoInteractions(reranker);
      denied.add("1");
      assertEquals(List.of("2"), search(taxonomy));
      query.setSearchingUser("8");
      assertEquals(List.of(), search(taxonomy));
    }
  }

  private SearchResult classified(String id) {
    var result = mock(SearchResult.class);
    when(result.getInstanceId()).thenReturn(APP);
    when(result.getType()).thenReturn("Publication");
    when(result.getId()).thenReturn(id);
    return result;
  }

  @Test
  void retrievesMoreCandidatesWhenNearestDocumentsAreDenied() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      for (int i = 1; i <= 51; i++) {
        denied.add(String.valueOf(i));
        add(String.valueOf(i), "interdit", today, null);
      }
      add("52", "mission", today, null);
      assertEquals(List.of("52"), search(List.of()));
    }
  }

  @Test
  void preservesExplicitSyntaxAndFallsBackWhenNoVectorIsAvailable() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      add("1", "voyage", today, null);
      add("2", "mission", today, null);
      query.setQuery("\"voyage\"");
      assertEquals(List.of("1"), search(List.of()));
      verify(embeddings, never()).embedQuery(anyString());
      query.setQuery("voyage");
      when(embeddings.embedQuery("voyage")).thenReturn(Optional.empty());
      assertEquals(List.of("1"), search(List.of()));
    }
  }

  @Test
  void distinguishesNaturalQuestionsFromLuceneWildcards() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      add("1", "voyage", today, null);
      query.setQuery("voyag?");
      assertEquals(List.of("1"), search(List.of()));
      verify(embeddings, never()).embedQuery(anyString());
      query.setQuery("Quel voyage ?");
      search(List.of());
      verify(embeddings).embedQuery("quel voyage ?");
    }
  }

  @Test
  void keepsLexicalResultsWhenVectorDimensionsDoNotMatch() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      add("1", "voyage", today, null);
      add("2", "mission", today, null);
      when(embeddings.embedQuery("voyage")).thenReturn(Optional.of(new float[]{1, 0}));
      assertEquals(List.of("1"), search(List.of()));
      verify(embeddings).embedQuery("voyage");
    }
  }

  @Test
  void lexicalReplayRechecksComponentAccessWithoutAResourceAuthorizer() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS);
         var auth = mockStatic(ComponentAuthorization.class)) {
      auth.when(ComponentAuthorization::getAll).thenReturn(Set.of());
      add("1", "voyage", today, null);
      IndexManager.get().flush();
      query.addComponent("quickinfo2");
      for (boolean hybrid : List.of(false, true)) {
        settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(hybrid);
        query.setQuery(hybrid ? "\"voyage\"" : "voyage");
        when(organization.getAvailCompoIds("7")).thenReturn(new String[]{APP, "quickinfo2"});
        assertEquals(1, engine.searchContributions(query, List.of()).getEntries().size());
        when(organization.getAvailCompoIds("7")).thenReturn(new String[]{"quickinfo2"});
        assertTrue(engine.searchContributions(query, List.of()).getEntries().isEmpty());
        assertEquals(Set.of(APP, "quickinfo2"), query.getWhereToSearch());
      }
    }
  }

  @Test
  void revokedLexicalPrefixRestartsEvenWhenScoredCandidatesDoNotChange() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::progressiveBatchSize).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::progressiveCandidateLimit).thenReturn(2);
      add("1", "voyage", today, null);
      add("2", "billet", today, null);
      add("3", "mission", today, null);
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{3}));
      assertEquals(List.of("1", "2"), search(List.of()));
      assertNotNull(query.getNextRerankingCursor());
      query.setRerankingCursor(query.getNextRerankingCursor());
      denied.add("1");
      assertEquals(List.of("2"), search(List.of()));
      assertTrue(query.isRerankingRestarted());
      verify(reranker, times(2)).score("voyage", List.of("billet"));
    }
  }

  @Test
  void doesNotExtendSearchToComponentsWithoutResourceAuthorization() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS);
         var auth = mockStatic(ComponentAuthorization.class)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      auth.when(ComponentAuthorization::getAll).thenReturn(Set.of());
      add("1", "voyage", today, null);
      add("2", "mission", today, null);
      IndexManager.get().flush();
      assertEquals(List.of("1"), engine.searchContributions(query, List.of()).getEntries()
          .stream().map(MatchingIndexEntry::getObjectId).toList());
    }
  }

  @Test
  void directoryVisibilityUsesTheSearchingUsersDomain() throws Exception {
    var viewer = mock(User.class);
    var target = mock(User.class);
    when(viewer.getDomainId()).thenReturn("1");
    when(target.getDomainId()).thenReturn("2");
    var entry = new FullIndexEntry(new IndexEntryKey(UserIndexation.COMPONENT_ID,
        UserIndexation.OBJECT_TYPE, "123"));
    entry.setTitle("voyage");
    entry.setCreationDate(today);
    entry.setCreationUser("0");
    IndexManager.get().addIndexEntry(entry);
    query.addComponent(UserIndexation.COMPONENT_ID);
    try (var users = mockStatic(User.class);
         var domains = mockStatic(DomainProperties.class);
         var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      users.when(() -> User.getById("7")).thenReturn(viewer);
      users.when(() -> User.getById("123")).thenReturn(target);
      domains.when(DomainProperties::areDomainsNonVisibleToOthers).thenReturn(true);
      assertEquals(List.of(), search(List.of()));
      when(target.getDomainId()).thenReturn("1");
      assertEquals(List.of("123"), search(List.of()));
    }
  }

  @Test
  @EnabledIfSystemProperty(named = "e5.test.directory", matches = ".+")
  void realQuestionRetrievesOnlyAuthorizedClassifiedContent() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS);
         var model = LocalEmbeddingServiceTest.openTestModel()) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      when(embeddings.embedPassage(anyString())).thenAnswer(call ->
          model.embedPassage(call.getArgument(0)));
      when(embeddings.embedQuery(anyString())).thenAnswer(call ->
          model.embedQuery(call.getArgument(0)));
      query.setQuery("Comment me faire rembourser un déplacement professionnel ?");
      query.setTaxonomyPosition("1=2");
      query.setRequestedCreatedBefore(today);
      add("1", "Saisir une note de frais après une mission", today.minusDays(1), null);
      add("2", "Remboursement de déplacement", today.minusDays(1), null);
      add("3", "Déplacement professionnel", today.plusDays(2), null);
      add("4", "Frais professionnels", today.minusDays(1), null);
      denied.add("2");
      assertEquals(List.of("1"), search(Stream.of("1", "2", "3").map(this::classified).toList()));
      verify(embeddings).embedQuery(query.getQuery());
    }
  }

  @Test
  void bothPathsUseTheSameUpdateDateAndAuthor() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      add("1", "voyage", today, null);
      add("2", "mission", today, null);
      query.setRequestedAuthor("1");
      assertEquals(List.of(), search(List.of()));
      query.setRequestedAuthor("0");
      query.setRequestedUpdatedAfter(today.plusDays(2));
      assertEquals(List.of(), search(List.of()));
      query.setRequestedUpdatedAfter(today.minusDays(1));
      assertEquals(List.of("1", "2"), search(List.of()));
    }
  }

  @Test
  void onlyRootFolderExclusionIsOptionalWithOrWithoutVectors() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      for (String id : List.of("0", "1", "2", "42")) {
        var node = new FullIndexEntry(new IndexEntryKey(APP, "Node", id));
        node.setTitle("Accueil voyage");
        node.setCreationDate(today);
        node.setLastModificationDate(today);
        node.setCreationUser("0");
        IndexManager.get().addIndexEntry(node);
      }
      add("0", "voyage", today, null);
      for (boolean excludeRoot : List.of(true, false)) {
        settings.when(SearchEnginePropertiesManager::isHybridRootFolderExcluded)
            .thenReturn(excludeRoot);
        var expected = excludeRoot ? List.of("0", "42") : List.of("0", "0", "42");
        when(embeddings.embedQuery("voyage")).thenReturn(Optional.of(vector(0)));
        assertEquals(expected, search(List.of()).stream().sorted().toList());
        when(embeddings.embedQuery("voyage")).thenReturn(Optional.empty());
        assertEquals(expected, search(List.of()).stream().sorted().toList());
      }
    }
  }

  @Test
  void preservesAuthorizedHiddenMatchesAndLexicalScopesInBothModes() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::progressiveCandidateLimit).thenReturn(1);
      when(organization.getAvailCompoIds("7")).thenReturn(new String[]{APP, "quickinfo2"});
      query.addComponent("quickinfo2");
      when(embeddings.embedQuery(anyString())).thenReturn(Optional.of(vector(0)));
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{-9}));
      for (String id : List.of("1", "2", "3", "4")) {
        var entry = new FullIndexEntry(new IndexEntryKey(
            id.equals("3") ? "quickinfo2" : APP, "Publication", id));
        entry.setTitle(id.equals("3") ? "voyage international" : "Dossier");
        if (id.equals("1")) {
          entry.setKeywords("voyage international volume15614");
        } else {
          entry.addTextContent("voyage international");
        }
        entry.setCreationDate(today);
        entry.setLastModificationDate(today);
        entry.setCreationUser("0");
        IndexManager.get().addIndexEntry(entry);
      }
      var linked = new FullIndexEntry(new IndexEntryKey(APP, "Comment", "6", "1"));
      linked.setTitle("voyage international");
      linked.setCreationDate(today);
      linked.setCreationUser("0");
      IndexManager.get().addIndexEntry(linked);
      denied.add("4");
      add("5", "billet", today, null);
      for (int batch : List.of(0, 1)) {
        settings.when(SearchEnginePropertiesManager::progressiveBatchSize).thenReturn(batch);
        for (String text : List.of("voyage", "voyage international")) {
          query.setQuery(text);
          assertEquals(List.of("1", "2", "3", "6"), search(List.of()).stream().sorted().toList());
        }
        query.setQuery("volume15614");
        when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{5}));
        assertEquals(List.of("1"), search(List.of()));
        when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{-9}));
      }
    }
  }

  @Test
  void rejectsASingleWeakCandidateOnlyWhenFilteringIsEnabled() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(10);
      add("1", "billet", today, null);
      assertEquals(List.of("1"), search(List.of()));
      verifyNoInteractions(reranker);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-3f);
      when(reranker.score("voyage", List.of("billet"))).thenReturn(Optional.of(new float[]{-5}));
      assertEquals(List.of(), search(List.of()));
    }
  }

  @Test
  void singleTermKeepsAuthorizedTitlesAndDescriptionsOutsideTheScoringWindow() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::progressiveCandidateLimit).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      query.setQuery("justificatifs");
      when(embeddings.embedQuery("justificatifs")).thenReturn(Optional.of(vector(0)));
      add("1", "Justificatifs de frais", today, null);
      add("2", "Mission", today, null, "Vérifier les justificatifs avant validation");
      add("3", "Justificatifs confidentiels", today, null);
      denied.add("3");
      add("4", "billet", today, null);
      when(reranker.score("justificatifs", List.of("billet"))).thenReturn(Optional.of(new float[]{-9}));
      for (int batch : List.of(0, 1)) {
        settings.when(SearchEnginePropertiesManager::progressiveBatchSize).thenReturn(batch);
        assertEquals(List.of("1", "2"), search(List.of()).stream().sorted().toList());
      }
      verify(reranker, times(2)).score("justificatifs", List.of("billet"));
      verifyNoMoreInteractions(reranker);
    }
  }

  @Test
  void filtersWeakScoresAndUnscoredNeighboursOnlyOnSuccessfulInference() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(2);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-3f);
      query.setQuery("voyage professionnel");
      when(embeddings.embedQuery("voyage professionnel")).thenReturn(Optional.of(vector(0)));
      add("1", "voyage professionnel", today, null);
      add("2", "billet", today, null);
      add("3", "mission", today, null);
      when(reranker.score(anyString(), anyList()))
          .thenReturn(Optional.of(new float[]{-4, -3})).thenReturn(Optional.empty());
      assertEquals(List.of("2"), search(List.of()));
      assertEquals(List.of("1", "2", "3"), search(List.of()));
    }
  }

  @Test
  void multiWordLexicalMatchesBeyondTheScoredWindowCannotBypassTheThreshold() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      query.setQuery("voyage professionnel");
      when(embeddings.embedQuery("voyage professionnel")).thenReturn(Optional.of(vector(0)));
      add("1", "voyage professionnel", today, null);
      add("2", "voyage professionnel international", today, null);
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{-2}))
          .thenReturn(Optional.empty());
      assertEquals(List.of(), search(List.of()));
      assertEquals(2, search(List.of()).size());
    }
  }

  @Test
  void rejectsPrefixConfusionButAllowsWholeWordsAndSemanticParaphrases() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(10);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      query.setQuery("voyage sur Mars");
      when(embeddings.embedQuery(anyString())).thenReturn(Optional.of(vector(0)));
      add("1", "Visite médicale à Marseille", today, null);
      add("2", "Mission vers Mars", today, null);
      add("3", "Expédition vers la planète rouge", today, null);
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{5, 4, 3}));
      assertEquals(List.of("2", "3"), search(List.of()).stream().sorted().toList());
    }
  }

  @Test
  void prefersTheRequestedSubjectAndPlaceWhenBothAreAvailable() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(10);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      when(embeddings.embedQuery(anyString())).thenReturn(Optional.of(vector(0)));
      add("1", "Ateliers de poterie à Brest", today, null, "Site de Brest");
      add("2", "Cours de dessin à Brest", today, null, "Site de Brest");
      add("3", "Ateliers de poterie à Rouen", today, null, "Site de Rouen");
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{2, 2, 2}));
      query.setQuery("Où apprendre la poterie à Brest ?");
      assertEquals(List.of("1"), search(List.of()));
      query.setQuery("Quelles activités à Brest ?");
      assertEquals(List.of("1", "2"), search(List.of()).stream().sorted().toList());
    }
  }

  @Test
  void distinguishesFullReferencesAndShortPhrasesFromSimilarMatches() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(10);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      when(embeddings.embedQuery(anyString())).thenReturn(Optional.of(vector(0)));
      add("1", "Dossier Soleil AB-117", today, null);
      add("2", "Dossier Nuage CD-117", today, null);
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{4, 4}));
      query.setQuery("AB-117");
      assertEquals(List.of("1"), search(List.of()));
      query.setQuery("XY-117");
      assertEquals(List.of(), search(List.of()));
      query.setQuery("volume15614");
      assertEquals(List.of(), search(List.of()));
      query.setQuery("Dossier Nuage");
      assertEquals(List.of("2"), search(List.of()));
    }
  }

  @Test
  void onlyReranksTheAuthorizedWindowAndKeepsTheTailOnFailure() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(2);
      add("1", "voyage", today, null);
      add("2", "billet", today, null);
      add("3", "mission", today, null);
      add("4", "interdit", today, null);
      add("5", "hors classement", today, null);
      add("6", "ancien", today.minusMonths(2), null);
      denied.add("4");
      query.setRequestedCreatedAfter(today.minusWeeks(1));
      query.setTaxonomyPosition("1=2");
      var taxonomy = Stream.of("1", "2", "3", "4", "6").map(this::classified).toList();
      when(reranker.score("voyage", List.of("voyage", "billet")))
          .thenReturn(Optional.of(new float[]{-3, 5})).thenReturn(Optional.empty());
      assertEquals(List.of("2", "1", "3"), search(taxonomy));
      assertEquals(List.of("1", "2", "3"), search(taxonomy));
      verify(reranker, times(2)).score("voyage", List.of("voyage", "billet"));
      verifyNoMoreInteractions(reranker);
    }
  }

  @Test
  @EnabledIfSystemProperty(named = "e5.test.directory", matches = ".+")
  @EnabledIfSystemProperty(named = "reranker.test.directory", matches = ".+")
  void realModelsRerankFrenchResultsAfterAccessChecks() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS);
         var model = LocalEmbeddingServiceTest.openTestModel();
         var crossEncoder = LocalRerankerTest.openTestModel()) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::rerankingLimit).thenReturn(10);
      when(embeddings.embedPassage(anyString())).thenAnswer(call ->
          model.embedPassage(call.getArgument(0)));
      when(embeddings.embedQuery(anyString())).thenAnswer(call ->
          model.embedQuery(call.getArgument(0)));
      when(reranker.score(anyString(), anyList())).thenAnswer(call ->
          crossEncoder.score(call.getArgument(0), call.getArgument(1)));
      query.setQuery("Comment me faire rembourser un déplacement professionnel ?");
      add("1", "Réinitialiser le mot de passe de la messagerie.", today, null);
      add("2", "Demander le remboursement des frais de déplacement sur le portail RH.", today, null);
      add("3", "Remboursement confidentiel", today, null);
      denied.add("3");
      assertEquals(List.of("2", "1"), search(List.of()));
      verify(reranker).score(eq(query.getQuery()), argThat(texts ->
          texts.size() == 2 && texts.stream().noneMatch(t -> t.contains("confidentiel"))));
    }
  }

  @Test
  void progressiveResultsAreCumulativeIdempotentAndRespectTheCap() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::progressiveBatchSize).thenReturn(2);
      settings.when(SearchEnginePropertiesManager::progressiveCandidateLimit).thenReturn(3);
      settings.when(SearchEnginePropertiesManager::rerankingMinimumScore).thenReturn(-1.5f);
      add("1", "trajet", today, null);
      add("2", "billet", today, null);
      add("3", "avion", today, null);
      add("4", "mission", today, null);
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{1, -3}))
          .thenReturn(Optional.of(new float[]{5}));
      assertEquals(List.of("1"), search(List.of()));
      String cursor = query.getNextRerankingCursor();
      assertNotNull(cursor);
      assertEquals(List.of("1"), search(List.of()));
      assertEquals(cursor, query.getNextRerankingCursor());
      query.setRerankingCursor(cursor);
      assertEquals(List.of("1", "3"), search(List.of()));
      assertNull(query.getNextRerankingCursor());
      assertEquals(List.of("1", "3"), search(List.of()));
      query.setRerankingCursor(null);
      assertEquals(List.of("1"), search(List.of()));
      verify(reranker).score("voyage", List.of("trajet", "billet"));
      verify(reranker).score("voyage", List.of("avion"));
      verifyNoMoreInteractions(reranker);
    }
  }

  @Test
  void refreshedPermissionsAndFiltersInvalidateProgress() throws Exception {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      settings.when(SearchEnginePropertiesManager::progressiveBatchSize).thenReturn(1);
      settings.when(SearchEnginePropertiesManager::progressiveCandidateLimit).thenReturn(15);
      add("1", "trajet", today, null);
      add("2", "billet", today, null);
      add("3", "mission", today.minusDays(5), null);
      when(reranker.score(anyString(), anyList())).thenReturn(Optional.of(new float[]{3}));
      assertEquals(List.of("1"), search(List.of()));
      query.setRerankingCursor(query.getNextRerankingCursor());
      denied.add("1");
      assertEquals(List.of("2"), search(List.of()));
      assertTrue(query.isRerankingRestarted());
      query.setRerankingCursor(query.getNextRerankingCursor());
      query.setRequestedCreatedAfter(today.minusDays(2));
      assertEquals(List.of("2"), search(List.of()));
      assertTrue(query.isRerankingRestarted());
      assertNull(query.getNextRerankingCursor());
      verify(reranker, times(2)).score("voyage", List.of("billet"));
    }
  }

  private class Rules implements ComponentAuthorization {
    @Override
    public boolean isRelatedTo(String instanceId) {
      return APP.equals(instanceId);
    }

    @Override
    public <T> Stream<T> filter(Collection<T> resources,
        Function<T, ComponentResourceReference> converter, String user,
        AccessControlOperation... operations) {
      return resources.stream().filter(r -> !denied.contains(converter.apply(r).getLocalId()));
    }
  }
}
