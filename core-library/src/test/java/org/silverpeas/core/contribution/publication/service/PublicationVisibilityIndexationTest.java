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
package org.silverpeas.core.contribution.publication.service;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.core.contribution.publication.model.PublicationPK;
import org.silverpeas.core.index.indexing.model.FullIndexEntry;
import org.silverpeas.core.index.indexing.model.IndexEntry;
import org.silverpeas.core.index.indexing.model.IndexEntryKey;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Checks the visibility period of a publication is indexed with the time it starts and ends, so
 * that a publication isn't found by a search once its visibility has ended in the day (bug
 * #15662).
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class PublicationVisibilityIndexationTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

  @Test
  void theVisibilityPeriodIsIndexedWithItsStartAndEndTimes() {
    PublicationDetail publication = publication()
        .setBeginDateTime(toDate(DAY), "10:30")
        .setEndDateTime(toDate(DAY), "14:15")
        .build();

    FullIndexEntry indexEntry = index(publication);

    assertThat(indexEntry.getStartDate(), is("20261218103000"));
    assertThat(indexEntry.getEndDate(), is("20261218141500"));
  }

  @Test
  void aVisibilityEndingADayWithoutTimeEndsAtTheStartOfThisDay() {
    // as the publication itself says it: see PublicationDetail#getVisibility()
    PublicationDetail publication = publication()
        .setEndDateTime(toDate(DAY), null)
        .build();

    FullIndexEntry indexEntry = index(publication);

    assertThat(indexEntry.getStartDate(), is(IndexEntry.START_DATE_DEFAULT));
    assertThat(indexEntry.getEndDate(), is("20261218000000"));
  }

  @Test
  void aPublicationWithoutVisibilityPeriodIsIndexedAsVisibleForever() {
    FullIndexEntry indexEntry = index(publication().build());

    assertThat(indexEntry.getStartDate(), is(IndexEntry.START_DATE_DEFAULT));
    assertThat(indexEntry.getEndDate(), is(IndexEntry.END_DATE_DEFAULT));
  }

  @Test
  void theVisibilityPeriodChangedAfterBeingReadIsTheOneIndexed() {
    PublicationDetail publication = publication()
        .setEndDateTime(toDate(DAY), "14:15")
        .build();
    assertThat(publication.getVisibility().getSpecificPeriod().isPresent(), is(true));

    publication.setBeginDate(toDate(DAY.minusDays(1)));
    publication.setBeginHour("08:00");
    publication.setEndDate(toDate(DAY.plusDays(1)));
    publication.setEndHour("09:45");
    FullIndexEntry indexEntry = index(publication);

    assertThat(indexEntry.getStartDate(), is("20261217080000"));
    assertThat(indexEntry.getEndDate(), is("20261219094500"));
  }

  private static PublicationDetail.Builder publication() {
    return PublicationDetail.builder("fr")
        .setPk(new PublicationPK("10", "quickinfo1"))
        .setNameAndDescription("A news", "")
        .created(new Date(), "1")
        .updated(new Date(), "1");
  }

  private static FullIndexEntry index(PublicationDetail publication) {
    FullIndexEntry indexEntry =
        new FullIndexEntry(new IndexEntryKey("quickinfo1", "Publication", "10"));
    DefaultPublicationService.setIndexEntryFromPubDetail(indexEntry, publication);
    return indexEntry;
  }

  private static Date toDate(LocalDate date) {
    return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
  }
}
