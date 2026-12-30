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
package org.silverpeas.core.silverstatistics.volume.service;

import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests on the cumulation of the statistics of the day into the statistics of their
 * month, as done each night by the {@link SilverStatistics} service with the statistic settings of
 * Silverpeas: the connections and the accesses are added to the ones of the month, the volumes
 * replace the ones of the month, the statistics of the month older than the purge delay are
 * deleted and the statistics of the day are then cleared.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData
class SilverStatisticsCumulIT {

  private static final String DAY = LocalDate.now().minusDays(1).toString();
  private static final String MONTH = LocalDate.parse(DAY).withDayOfMonth(1).toString();
  private static final String OUTDATED_MONTH =
      LocalDate.now().minusYears(11).withDayOfMonth(1).toString();

  @Inject
  private SilverStatistics statistics;

  @BeforeEach
  void setUpStatistics() {
    Transaction.performInOne(() -> {
      insertConnection("SB_Stat_Connection", DAY, 2, 3, 100);
      insertConnection("SB_Stat_Connection", DAY, 3, 1, 50);
      insertConnection("SB_Stat_ConnectionCumul", MONTH, 2, 5, 500);
      insertConnection("SB_Stat_ConnectionCumul", OUTDATED_MONTH, 2, 1, 10);
      insertCount("SB_Stat_Access", "countAccess", DAY, 4);
      insertCount("SB_Stat_AccessCumul", "countAccess", MONTH, 6);
      insertCount("SB_Stat_Volume", "countVolume", DAY, 7);
      insertCount("SB_Stat_VolumeCumul", "countVolume", MONTH, 2);
      return null;
    });
  }

  @Test
  void theConnectionsOfTheDayAreAddedToThoseOfTheMonth() throws SQLException {
    statistics.makeStatAllCumul();

    assertEquals(List.of(MONTH + " 2 8 600", MONTH + " 3 1 50"), connectionsOfTheMonths());
  }

  @Test
  void theAccessesOfTheDayAreAddedToThoseOfTheMonth() throws SQLException {
    statistics.makeStatAllCumul();

    assertEquals(List.of(MONTH + " 2 kmelia1000 10"), countsIn("SB_Stat_AccessCumul", "countAccess"));
  }

  @Test
  void theVolumesOfTheDayReplaceThoseOfTheMonth() throws SQLException {
    statistics.makeStatAllCumul();

    assertEquals(List.of(MONTH + " 2 kmelia1000 7"), countsIn("SB_Stat_VolumeCumul", "countVolume"));
  }

  @Test
  void theOutdatedStatisticsOfTheMonthsArePurged() throws SQLException {
    statistics.makeStatAllCumul();

    assertTrue(connectionsOfTheMonths().stream().noneMatch(c -> c.startsWith(OUTDATED_MONTH)));
  }

  @Test
  void theStatisticsOfTheDayAreCleared() throws SQLException {
    statistics.makeStatAllCumul();

    for (String table : List.of("SB_Stat_Connection", "SB_Stat_Access", "SB_Stat_Volume")) {
      assertEquals(0, JdbcSqlQuery.countAll().from(table).execute(), table);
    }
  }

  private static void insertConnection(final String table, final String date, final int userId,
      final long count, final long duration) throws SQLException {
    JdbcSqlQuery.insertInto(table)
        .withInsertParam("dateStat", date)
        .withInsertParam("userId", userId)
        .withInsertParam("countConnection", count)
        .withInsertParam("duration", duration)
        .execute();
  }

  private static void insertCount(final String table, final String counter, final String date,
      final long count) throws SQLException {
    JdbcSqlQuery.insertInto(table)
        .withInsertParam("dateStat", date)
        .withInsertParam("userId", 2)
        .withInsertParam("peasType", "kmelia")
        .withInsertParam("spaceId", "WA1")
        .withInsertParam("componentId", "kmelia1000")
        .withInsertParam(counter, count)
        .execute();
  }

  private static List<String> connectionsOfTheMonths() throws SQLException {
    return JdbcSqlQuery.select("dateStat, userId, countConnection, duration")
        .from("SB_Stat_ConnectionCumul")
        .orderBy("userId, dateStat")
        .execute(r -> r.getString(1) + " " + r.getInt(2) + " " + r.getLong(3) + " " + r.getLong(4));
  }

  private static List<String> countsIn(final String table, final String counter)
      throws SQLException {
    return JdbcSqlQuery.select("dateStat, userId, componentId, " + counter)
        .from(table)
        .execute(r -> r.getString(1) + " " + r.getInt(2) + " " + r.getString(3) + " " +
            r.getLong(4));
  }
}
