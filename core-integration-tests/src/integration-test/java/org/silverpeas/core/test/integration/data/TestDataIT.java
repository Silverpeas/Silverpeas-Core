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
package org.silverpeas.core.test.integration.data;

import jakarta.inject.Inject;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.silverpeas.core.admin.service.AdminException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.persistence.Transaction;
import org.silverpeas.core.persistence.jdbc.sql.JdbcSqlQuery;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.sql.SQLException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Integration tests on the management of the data by {@link TestDataExtension}. The tests are
 * ordered: a test modifying the data is followed by a test checking the common data set is
 * restored.
 *
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TestDataIT {

  private static final long USERS_IN_COMMON_DATA_SET = 5;
  private static final int HOMER = 4;
  private static final String HOMER_LAST_NAME = "Homer";
  private static final String SIMPSON = "Simpson";

  @Inject
  private Administration admin;

  @Test
  @Order(1)
  void theCommonDataSetIsLoadedAndTheCachesAreUpToDate() throws SQLException, AdminException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET));
    assertThat(admin.getUserDetail(String.valueOf(HOMER)).getLastName(), is(HOMER_LAST_NAME));
  }

  @Test
  @Order(2)
  @ModifiesData("test-data-set.sql")
  void aDedicatedDataSetIsLoadedOnTopOfTheCommonOne() throws SQLException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET + 1));
    assertThat(lastNameOfUser(6), is(SIMPSON));

    Transaction.performInOne(() ->
        JdbcSqlQuery.update("st_user").withUpdateParam("lastName", SIMPSON).where("id = ?", HOMER)
            .execute());
    assertThat(lastNameOfUser(HOMER), is(SIMPSON));
  }

  @Test
  @Order(3)
  void theCommonDataSetIsRestoredAfterATestModifyingTheData()
      throws SQLException, AdminException {
    assertThat(countUsers(), is(USERS_IN_COMMON_DATA_SET));
    assertThat(lastNameOfUser(HOMER), is(HOMER_LAST_NAME));
    assertThat(admin.getUserDetail(String.valueOf(HOMER)).getLastName(), is(HOMER_LAST_NAME));
  }

  private static long countUsers() throws SQLException {
    return JdbcSqlQuery.countAll().from("st_user").execute();
  }

  private static String lastNameOfUser(int id) throws SQLException {
    return JdbcSqlQuery.select("lastName").from("st_user").where("id = ?", id)
        .executeUnique(row -> row.getString(1));
  }
}
