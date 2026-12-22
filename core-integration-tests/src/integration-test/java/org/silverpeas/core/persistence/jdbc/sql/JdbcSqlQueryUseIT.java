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

package org.silverpeas.core.persistence.jdbc.sql;

import org.junit.jupiter.api.Test;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the use of the {@link JdbcSqlQuery} class in the persistence of business
 * objects.
 */
@IntegrationTest
@ModifiesData({"/org/silverpeas/core/persistence/datasource/create_table.sql",
    "jdbc-sql-query-use-data-set.sql"})
class JdbcSqlQueryUseIT {

  @Test
  void getHugoLambert() throws SQLException {
    final String id = "person_1";
    assertPersistedPerson(id, p -> {
      assertThat(p.get("id"), is(id));
      assertThat(p.get("firstName"), is("Hugo"));
      assertThat(p.get("lastName"), is("Lambert"));
      assertThat(p.get("birthday"), is(java.sql.Date.valueOf(LocalDate.parse("1980-01-01"))));
      assertThat(p.get("createDate"), is(Timestamp.valueOf("2013-11-21 09:57:30.003")));
      assertThat(p.get("lastUpdateDate"), is(Timestamp.valueOf("2013-11-21 09:57:30.003")));
      assertThat(p.get("createdBy"), is("1"));
      assertThat(p.get("lastUpdatedBy"), is("1"));
      assertThat(p.get("version"), is(0L));
    });
  }

  @Test
  void saveNewPerson() throws SQLException {
    final String id = "person_42";
    final Timestamp now = new Timestamp(new Date().getTime());
    final java.sql.Date birthday = java.sql.Date.valueOf("1985-06-15");

    // save new person
    Transaction.performInOne(() -> {
      long insertCount = JdbcSqlQuery.insertInto("test_persons")
          .withInsertParam("id", id)
          .withInsertParam("firstName", "Paul")
          .withInsertParam("lastName", "Martin")
          .withInsertParam("birthday", birthday)
          .withInsertParam("createDate", now)
          .withInsertParam("lastUpdateDate", now)
          .withInsertParam("createdBy", "42")
          .withInsertParam("lastUpdatedBy", "42")
          .withInsertParam("version", 0L)
          .execute();
      assertThat(insertCount, is(1L));
      return null;
    });

    // check the new person was correctly saved
    assertPersistedPerson(id, p -> {
      assertThat(p.get("id"), is(id));
      assertThat(p.get("firstName"), is("Paul"));
      assertThat(p.get("lastName"), is("Martin"));
      assertThat(p.get("birthday"), is(birthday));
      assertThat(p.get("createDate"), is(now));
      assertThat(p.get("lastUpdateDate"), is(now));
      assertThat(p.get("createdBy"), is("42"));
      assertThat(p.get("lastUpdatedBy"), is("42"));
      assertThat(p.get("version"), is(0L));
    });
  }

  private void assertPersistedPerson(String id, Consumer<Map<String, Object>> assertion)
      throws SQLException {
    JdbcSqlQuery.select(
        "id, firstName, lastName, birthday, createDate, createdBy, lastUpdateDate, lastUpdatedBy," +
            " version").from("test_persons").where("id = ?", id).executeUnique(rs -> {
      Map<String, Object> personData = new HashMap<>();
      personData.put("id", rs.getString("id"));
      personData.put("firstName", rs.getString("firstName"));
      personData.put("lastName", rs.getString("lastName"));
      personData.put("birthday", rs.getDate("birthday"));
      personData.put("createDate", rs.getTimestamp("createDate"));
      personData.put("lastUpdateDate", rs.getTimestamp("lastUpdateDate"));
      personData.put("createdBy", rs.getString("createdBy"));
      personData.put("lastUpdatedBy", rs.getString("lastUpdatedBy"));
      personData.put("version", rs.getLong("version"));
      assertion.accept(personData);
      return null;
    });
  }
}
