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
package org.silverpeas.core.silverstatistics.access.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.ResourceReference;
import org.silverpeas.core.admin.PaginationPage;
import org.silverpeas.core.silverstatistics.access.model.HistoryByUser;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.SilverpeasList;

import java.util.List;
import java.util.stream.Collectors;

import static java.util.Collections.singleton;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the access history of a resource, the readers being the ones having
 * accessed it.
 */
@IntegrationTest
@ModifiesData("access-history-dataset.sql")
class StatisticAccessHistoryIT {

  private static final String PUBLICATION = "Publication";
  private static final int ACCESS = 1;
  private static final ResourceReference THE_PUBLICATION =
      new ResourceReference("42", "kmelia1000");

  @Inject
  private StatisticService statisticService;

  @Test
  void eachReaderIsGotOnceFromTheMostRecentAccessToTheOldestOne() {
    SilverpeasList<HistoryByUser> readers =
        statisticService.getHistoryByUser(THE_PUBLICATION, ACCESS, PUBLICATION, null, null);

    assertThat(readerIds(readers), contains("3", "2", "4"));
    assertThat(readers.get(0).getNbAccess(), is(1));
    assertThat(readers.get(1).getNbAccess(), is(2));
  }

  @Test
  void theExcludedReadersAreNotGot() {
    SilverpeasList<HistoryByUser> readers = statisticService.getHistoryByUser(THE_PUBLICATION,
        ACCESS, PUBLICATION, singleton("3"), null);

    assertThat(readerIds(readers), contains("2", "4"));
  }

  @Test
  void theReadersCanBeGotPageByPage() {
    SilverpeasList<HistoryByUser> readers = statisticService.getHistoryByUser(THE_PUBLICATION,
        ACCESS, PUBLICATION, null, new PaginationPage(1, 2));

    assertThat(readerIds(readers), contains("3", "2"));

    readers = statisticService.getHistoryByUser(THE_PUBLICATION, ACCESS, PUBLICATION, null,
        new PaginationPage(2, 2));

    assertThat(readerIds(readers), contains("4"));

    // asking for a page beyond the last reader must just return no reader at all
    readers = statisticService.getHistoryByUser(THE_PUBLICATION, ACCESS, PUBLICATION, null,
        new PaginationPage(3, 2));

    assertThat(readerIds(readers), is(empty()));
  }

  @Test
  void noReaderIsGotWhenAllOfThemAreExcluded() {
    SilverpeasList<HistoryByUser> readers = statisticService.getHistoryByUser(THE_PUBLICATION,
        ACCESS, PUBLICATION, List.of("2", "3", "4"), new PaginationPage(2, 2));

    assertThat(readerIds(readers), is(empty()));
  }

  private List<String> readerIds(final List<HistoryByUser> readers) {
    return readers.stream().map(HistoryByUser::getUserId).collect(Collectors.toList());
  }
}
