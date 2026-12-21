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
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.index.indexing.IndexFileManager;
import org.silverpeas.core.index.indexing.IndexingLogger;
import org.silverpeas.core.index.indexing.parser.ParserManager;
import org.silverpeas.core.index.search.model.IndexSearcher;
import org.silverpeas.core.index.search.model.QueryDescription;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.util.DateUtil;
import org.silverpeas.kernel.test.annotations.TestManagedBeans;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.function.Consumer;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayWithSize;

/**
 * Checks, against a real Lucene index, that the contents are found by a search only within their
 * visibility period, down to the time of day at which this period starts or ends (bug #15662).
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
@TestManagedBeans({IndexManager.class, IndexSearcher.class})
class VisibilityPeriodSearchTest {

  private static final String COMPONENT_ID = "quickinfo1";
  private static final String OBJECT_TYPE = "Publication";
  private static final String OBJECT_ID = "42";

  @TestManagedMock
  private ParserManager parserManager;

  @TempDir
  Path indexRoot;

  private IndexManager indexManager;
  private IndexSearcher searcher;

  @BeforeEach
  void setUp() throws Exception {
    // the indexing logger is initialized at Silverpeas startup
    new IndexingLogger().init();
    IndexFileManager.configure(indexRoot.toString() + File.separator);
    indexManager = IndexManager.get();
    searcher = IndexSearcher.get();
  }

  @Test
  void contentWithoutVisibilityPeriodIsFound() throws Exception {
    indexContent(e -> {});
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(1));
  }

  @Test
  void contentWhoseVisibilityEndedSomeMinutesAgoIsNotFound() throws Exception {
    indexContent(e -> e.setEndDateTime(OffsetDateTime.now().minusMinutes(5)));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(0));
  }

  @Test
  void contentWhoseVisibilityEndsInSomeMinutesIsFound() throws Exception {
    indexContent(e -> e.setEndDateTime(OffsetDateTime.now().plusMinutes(5)));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(1));
  }

  @Test
  void contentWhoseVisibilityStartsInSomeMinutesIsNotFound() throws Exception {
    indexContent(e -> e.setStartDateTime(OffsetDateTime.now().plusMinutes(5)));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(0));
  }

  @Test
  void contentWhoseVisibilityStartedSomeMinutesAgoIsFound() throws Exception {
    indexContent(e -> e.setStartDateTime(OffsetDateTime.now().minusMinutes(5)));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(1));
  }

  @Test
  void contentVisibleUntilTodayIsFoundAllTheDay() throws Exception {
    indexContent(e -> e.setEndDate(LocalDate.now()));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(1));
  }

  @Test
  void contentVisibleUntilYesterdayIsNotFound() throws Exception {
    indexContent(e -> e.setEndDate(LocalDate.now().minusDays(1)));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(0));
  }

  @Test
  void contentVisibleFromTodayIsFoundAllTheDay() throws Exception {
    indexContent(e -> e.setStartDate(LocalDate.now()));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(1));
  }

  @Test
  void contentVisibleFromTomorrowIsNotFound() throws Exception {
    indexContent(e -> e.setStartDate(LocalDate.now().plusDays(1)));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(0));
  }

  @Test
  void contentIndexedWithTheFormerDayOnlyEndDateIsStillFoundOnItsLastDay() throws Exception {
    indexFormerContent(LocalDate.now());
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(1));
  }

  @Test
  void contentIndexedWithTheFormerDayOnlyEndDateIsNotFoundOnceThisDayIsPassed()
      throws Exception {
    indexFormerContent(LocalDate.now().minusDays(1));
    assertThat(searcher.search(queryOnTiti()), arrayWithSize(0));
  }

  private void indexContent(Consumer<FullIndexEntry> visibility) {
    FullIndexEntry indexEntry = newIndexEntry();
    visibility.accept(indexEntry);
    index(indexEntry);
  }

  /**
   * Indexes a content as it was before bug #15662: its end of visibility is just a day.
   */
  private void indexFormerContent(LocalDate endDay) {
    FullIndexEntry indexEntry =
        new FullIndexEntry(new IndexEntryKey(COMPONENT_ID, OBJECT_TYPE, OBJECT_ID)) {
          private static final long serialVersionUID = 1L;

          @Override
          public String getEndDate() {
            return DateUtil.formatAsLuceneDate(endDay);
          }
        };
    fill(indexEntry);
    index(indexEntry);
  }

  private FullIndexEntry newIndexEntry() {
    FullIndexEntry indexEntry =
        new FullIndexEntry(new IndexEntryKey(COMPONENT_ID, OBJECT_TYPE, OBJECT_ID));
    fill(indexEntry);
    return indexEntry;
  }

  private static void fill(FullIndexEntry indexEntry) {
    indexEntry.setCreationDate(LocalDate.now().minusMonths(1));
    indexEntry.setCreationUser("0");
    indexEntry.setTitle("News");
    indexEntry.addTextContent("Une actualité avec le terme titi");
  }

  private void index(FullIndexEntry indexEntry) {
    indexManager.addIndexEntry(indexEntry);
    indexManager.flush();
  }

  private static QueryDescription queryOnTiti() {
    QueryDescription query = new QueryDescription("titi");
    query.addComponent(COMPONENT_ID);
    return query;
  }
}
