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

import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.KnnFloatVectorQuery;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.FSDirectory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.index.indexing.IndexFileManager;
import org.silverpeas.core.index.indexing.IndexingLogger;
import org.silverpeas.core.index.indexing.parser.ParserManager;
import org.silverpeas.core.index.search.LocalEmbeddingService;
import org.silverpeas.core.index.search.LocalEmbeddingServiceTest;
import org.silverpeas.core.index.search.SearchEnginePropertiesManager;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.annotations.TestManagedBeans;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@EnableSilverTestEnv(context = JEETestContext.class)
@TestManagedBeans(IndexManager.class)
class VectorIndexingTest {
  private static final String COMPONENT = "quickinfo1";
  private static final IndexEntryKey KEY = new IndexEntryKey(COMPONENT, "Publication", "42");
  @TestManagedMock
  private ParserManager parserManager;
  @TestManagedMock
  private LocalEmbeddingService embeddings;
  private IndexManager manager;

  @BeforeEach
  void setUp(@TempDir Path root) throws Exception {
    new IndexingLogger().init();
    IndexFileManager.configure(root + File.separator);
    manager = IndexManager.get();
  }

  @Test
  void disabledSearchKeepsOnlyLexicalFields() throws IOException {
    index("mission");
    verifyNoInteractions(embeddings);
    checkIndex(1, 0, 0);
  }

  @Test
  void vectorFollowsUpdatesAndRemoval() throws IOException {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      when(embeddings.embedPassage("Frais\nmission")).thenReturn(Optional.of(vector(0)));
      when(embeddings.embedPassage("Frais\nrepas")).thenReturn(Optional.of(vector(1)));
      index("mission");
      checkIndex(1, 1, 1);
      index("repas");
      checkIndex(1, 1, 0.5f);
      manager.removeIndexEntry(KEY);
      manager.flush();
      checkIndex(0, 0, 0);
    }
  }

  @Test
  void missingEmbeddingLeavesTheUpdatedDocumentSearchable() throws IOException {
    try (var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      when(embeddings.embedPassage(anyString())).thenReturn(Optional.of(vector(0)))
          .thenReturn(Optional.empty());
      index("mission");
      checkIndex(1, 1, 1);
      index("repas");
      checkIndex(1, 0, 0);
    }
  }

  @Test
  @EnabledIfSystemProperty(named = "e5.test.directory", matches = ".+")
  void realModelRetrievesTravelExpensesFromTheSilverpeasIndex() throws IOException {
    try (var model = LocalEmbeddingServiceTest.openTestModel();
         var settings = mockStatic(SearchEnginePropertiesManager.class, CALLS_REAL_METHODS)) {
      settings.when(SearchEnginePropertiesManager::isHybridSearchEnabled).thenReturn(true);
      when(embeddings.embedPassage(anyString())).thenAnswer(call ->
          model.embedPassage(call.getArgument(0)));
      index(new IndexEntryKey(COMPONENT, "Publication", "43"), "Messagerie",
          "Changer son mot de passe.");
      index(KEY, "Note de frais", "Joindre ses justificatifs après une mission.");
      var query = model.embedQuery("Comment me faire rembourser un déplacement professionnel ?")
          .orElseThrow();
      try (var directory = FSDirectory.open(Path.of(manager.getIndexDirectoryPath(COMPONENT)));
           var reader = DirectoryReader.open(directory)) {
        var searcher = new IndexSearcher(reader);
        var hits = searcher.search(new KnnFloatVectorQuery(IndexManager.EMBEDDING, query, 2), 2);
        assertEquals(2, hits.scoreDocs.length);
        var first = reader.storedFields().document(hits.scoreDocs[0].doc);
        assertEquals(KEY.toString(), first.get(IndexManager.KEY));
      }
    }
  }

  private static float[] vector(int position) {
    var values = new float[384];
    values[position] = 1;
    return values;
  }

  private void index(String body) {
    index(KEY, "Frais", body);
  }

  private void index(IndexEntryKey key, String title, String body) {
    var entry = new FullIndexEntry(key);
    entry.setCreationDate(LocalDate.now());
    entry.setCreationUser("0");
    entry.setTitle(title);
    entry.addTextContent(body);
    manager.addIndexEntry(entry);
    manager.flush();
  }

  private void checkIndex(int count, int matches, float score) throws IOException {
    try (var directory = FSDirectory.open(Path.of(manager.getIndexDirectoryPath(COMPONENT)));
         var reader = DirectoryReader.open(directory)) {
      var searcher = new IndexSearcher(reader);
      assertEquals(count, reader.numDocs());
      assertEquals(count, searcher.count(new TermQuery(new Term(IndexManager.KEY, KEY.toString()))));
      var hits = searcher.search(new KnnFloatVectorQuery(IndexManager.EMBEDDING, vector(0), 5), 5);
      assertEquals(matches, hits.scoreDocs.length);
      if (matches > 0) {
        assertEquals(score, hits.scoreDocs[0].score, 0.00001f);
      }
    }
  }
}
