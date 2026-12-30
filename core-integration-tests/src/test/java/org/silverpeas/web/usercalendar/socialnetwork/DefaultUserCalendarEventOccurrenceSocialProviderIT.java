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
package org.silverpeas.web.usercalendar.socialnetwork;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.socialnetwork.model.SocialInformation;
import org.silverpeas.core.socialnetwork.model.SocialInformationType;
import org.silverpeas.core.socialnetwork.provider.SocialEventProvider;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

import static java.util.Collections.singletonList;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the social events provided by the personal calendars of the users. The
 * events are planned relatively to today, either in the next days or in the last ones, so that
 * they are respectively next events or last events for the provider:
 * <ul>
 *   <li>RDV1 the first day, both in the calendar of Homer and in the one of Hetfield;</li>
 *   <li>RDV4 and RDV3 the day after, in the calendar of Homer.</li>
 * </ul>
 */
@IntegrationTest
@ModifiesData("user-calendar-dataset.sql")
class DefaultUserCalendarEventOccurrenceSocialProviderIT {

  private static final String RDV_1_TITLE = "RDV1";
  private static final String RDV_3_TITLE = "RDV3";
  private static final String RDV_4_TITLE = "RDV4";
  private static final String HOMER = "4";
  private static final String HETFIELD = "2";

  private static final LocalDate TODAY = LocalDate.now();

  @Inject
  private SocialEventProvider<SocialInformation> socialEventsInterface;

  @Test
  void testGetSocialInformationsList() {
    LocalDate firstDay = planEventsFrom(TODAY.plusDays(1));
    final Date end = asDate(TODAY.plusDays(24));

    List<SocialInformation> list = socialEventsInterface
        .getSocialInformationsList(HOMER, null, asDate(TODAY.minusDays(6)), end);
    assertThat(toTitles(list), contains(RDV_1_TITLE, RDV_4_TITLE, RDV_3_TITLE));
    assertAllOfType(list, SocialInformationType.EVENT);
    assertCountOfMine(list, 3L);

    list = socialEventsInterface
        .getSocialInformationsList(HOMER, null, asDate(firstDay.plusDays(1)), end);
    // RDV4 and RDV3 are the same day, but RDV4 starts before RDV3
    assertThat(toTitles(list), contains(RDV_4_TITLE, RDV_3_TITLE));
    assertAllOfType(list, SocialInformationType.EVENT);
    assertCountOfMine(list, 2L);

    list = socialEventsInterface
        .getSocialInformationsList(HOMER, null, asDate(firstDay.plusDays(2)), end);
    assertThat(list, empty());
  }

  @Test
  void testGetNextEventsForMyContacts() {
    LocalDate firstDay = planEventsFrom(TODAY.plusDays(1));
    final List<String> myContactIds = singletonList(HOMER);
    final Date end = asDate(TODAY.plusDays(24));

    List<SocialInformation> list = socialEventsInterface
        .getSocialInformationListOfMyContacts(HETFIELD, myContactIds, asDate(TODAY.minusDays(6)),
            end);
    assertThat(toTitles(list), contains(RDV_1_TITLE, RDV_4_TITLE, RDV_3_TITLE));
    assertAllOfType(list, SocialInformationType.EVENT);
    assertCountOfMine(list, 0L);

    list = socialEventsInterface
        .getSocialInformationListOfMyContacts(HETFIELD, myContactIds,
            asDate(firstDay.plusDays(1)), end);
    assertThat(toTitles(list), contains(RDV_4_TITLE, RDV_3_TITLE));
    assertAllOfType(list, SocialInformationType.EVENT);
    assertCountOfMine(list, 0L);

    list = socialEventsInterface
        .getSocialInformationListOfMyContacts(HETFIELD, myContactIds,
            asDate(firstDay.plusDays(2)), end);
    assertThat(list, empty());
  }

  @Test
  void testGetLastEventsForMyContacts() {
    LocalDate firstDay = planEventsFrom(TODAY.minusDays(10));
    final List<String> myContactIds = singletonList(HOMER);
    final Date end = asDate(firstDay.plusDays(23));

    List<SocialInformation> list = socialEventsInterface
        .getLastSocialInformationsListOfMyContacts(HETFIELD, myContactIds,
            asDate(firstDay.minusDays(7)), end);
    assertThat(toTitles(list), contains(RDV_3_TITLE, RDV_4_TITLE, RDV_1_TITLE));
    assertAllOfType(list, SocialInformationType.LASTEVENT);
    assertCountOfMine(list, 0L);

    list = socialEventsInterface
        .getLastSocialInformationsListOfMyContacts(HETFIELD, myContactIds,
            asDate(firstDay.plusDays(1)), end);
    assertThat(toTitles(list), contains(RDV_3_TITLE, RDV_4_TITLE));
    assertAllOfType(list, SocialInformationType.LASTEVENT);
    assertCountOfMine(list, 0L);

    list = socialEventsInterface
        .getLastSocialInformationsListOfMyContacts(HETFIELD, myContactIds,
            asDate(firstDay.plusDays(2)), end);
    assertThat(list, empty());
  }

  @Test
  void testGetMyLastEvents() {
    LocalDate firstDay = planEventsFrom(TODAY.minusDays(10));
    final Date end = asDate(firstDay.plusDays(23));

    List<SocialInformation> list = socialEventsInterface
        .getMyLastSocialInformationsList(HOMER, asDate(firstDay.minusDays(7)), end);
    assertThat(toTitles(list), contains(RDV_3_TITLE, RDV_4_TITLE, RDV_1_TITLE));
    assertAllOfType(list, SocialInformationType.LASTEVENT);
    assertCountOfMine(list, 3L);

    list = socialEventsInterface
        .getMyLastSocialInformationsList(HOMER, asDate(firstDay.plusDays(1)), end);
    assertThat(toTitles(list), contains(RDV_3_TITLE, RDV_4_TITLE));
    assertAllOfType(list, SocialInformationType.LASTEVENT);
    assertCountOfMine(list, 2L);

    list = socialEventsInterface
        .getMyLastSocialInformationsList(HOMER, asDate(firstDay.plusDays(2)), end);
    assertThat(list, empty());
  }

  /**
   * Plans the events of the test from the specified day.
   * @param firstDay the day of the first event.
   * @return the specified day.
   */
  private static LocalDate planEventsFrom(final LocalDate firstDay) {
    LocalDate nextDay = firstDay.plusDays(1);
    Transaction.performInOne(() -> {
      planEvent("1", "CAL_ID_1", RDV_1_TITLE, firstDay.atTime(12, 0), "PRIVATE");
      planEvent("2", "CAL_ID_2", RDV_1_TITLE, firstDay.atTime(12, 0), "PRIVATE");
      planEvent("3", "CAL_ID_1", RDV_3_TITLE, nextDay.atTime(13, 0), "PUBLIC");
      planEvent("4", "CAL_ID_1", RDV_4_TITLE, nextDay.atTime(7, 0), "PUBLIC");
      return null;
    });
    return firstDay;
  }

  /**
   * Plans an event of one hour at the specified UTC date time in the given calendar.
   */
  private static void planEvent(final String id, final String calendarId, final String title,
      final LocalDateTime start, final String visibility) throws SQLException {
    Instant startDate = start.toInstant(ZoneOffset.UTC);
    Instant creationDate = startDate.minusSeconds(7L * 24 * 3600);
    String componentId = "ID_CMP_" + id;
    JdbcSqlQuery.insertInto("sb_cal_components")
        .withInsertParam("id", componentId)
        .withInsertParam("calendarId", calendarId)
        .withInsertParam("startDate", startDate)
        .withInsertParam("endDate", startDate.plusSeconds(3600))
        .withInsertParam("inDays", false)
        .withInsertParam("title", title)
        .withInsertParam("description", "")
        .withInsertParam("priority", 0)
        .withInsertParam("createDate", creationDate)
        .withInsertParam("createdBy", HOMER)
        .withInsertParam("lastUpdateDate", creationDate)
        .withInsertParam("lastUpdatedBy", HOMER)
        .withInsertParam("version", 0)
        .execute();
    JdbcSqlQuery.insertInto("sb_cal_event")
        .withInsertParam("id", "ID_E_" + id)
        .withInsertParam("componentId", componentId)
        .withInsertParam("visibility", visibility)
        .execute();
  }

  private static Date asDate(final LocalDate day) {
    return Date.from(day.atTime(LocalTime.MIDNIGHT).atZone(ZoneId.systemDefault()).toInstant());
  }

  private static List<String> toTitles(final List<SocialInformation> list) {
    return list.stream().map(SocialInformation::getTitle).toList();
  }

  private static void assertAllOfType(final List<SocialInformation> list,
      final SocialInformationType type) {
    assertThat(toSocialTypes(list).allMatch(type::equals), is(true));
  }

  private static Stream<SocialInformationType> toSocialTypes(final List<SocialInformation> list) {
    return list.stream().map(SocialInformation::getType).map(SocialInformationType::valueOf);
  }

  /**
   * The update information is here hacked by the provider: true means the event is in the
   * calendar of the requester, false means it is in the one of another user.
   */
  private static void assertCountOfMine(final List<SocialInformation> list,
      final long expectedCount) {
    assertThat(list.stream().filter(SocialInformation::isUpdated).count(), is(expectedCount));
  }
}
