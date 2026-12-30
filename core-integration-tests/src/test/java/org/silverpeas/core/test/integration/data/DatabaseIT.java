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

import org.dbunit.dataset.DataSetException;
import org.dbunit.dataset.ITable;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.silverpeas.core.test.integration.IntegrationTest;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/**
 * Integration tests on the access to the database given to the tests.
 *
 * @author mmoquillon
 */
@IntegrationTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseIT {

  private static final String USERS = "ST_USER";
  /**
   * The administrator 0 of the reference data and the users 1 to 7 of the common data set.
   */
  private static final int USERS_IN_COMMON_DATA_SET = 8;
  private static final int HOMER = 4;

  private static Connection connectionOfTheTest;
  private static Connection connectionOfAnotherThread;

  @Test
  @Order(1)
  void aConnectionIsOpenedForATest() throws SQLException, ExecutionException,
      InterruptedException {
    connectionOfTheTest = Database.openConnection();
    connectionOfAnotherThread = CompletableFuture.supplyAsync(() -> {
      try {
        return Database.openConnection();
      } catch (SQLException e) {
        throw new IllegalStateException(e);
      }
    }).get();
    assertThat(connectionOfTheTest.isClosed(), is(false));
    assertThat(connectionOfAnotherThread.isClosed(), is(false));
  }

  @Test
  @Order(2)
  void theConnectionsOpenedForATestAreClosedAfterIt() throws SQLException {
    assertThat(connectionOfTheTest.isClosed(), is(true));
    assertThat(connectionOfAnotherThread.isClosed(), is(true));
  }

  @Test
  void theActualDataInTheDatabaseCanBeGot() throws SQLException, DataSetException {
    ITable users = Database.getActualDataSet(Database.openConnection()).getTable(USERS);
    assertThat(users.getRowCount(), is(USERS_IN_COMMON_DATA_SET));

    Database.TableRow homer = Database.getTableRowFor(users, "id", HOMER);
    assertThat(homer, notNullValue());
    assertThat(homer.getString("lastName"), is("Homer"));
    assertThat(homer.getInteger("domainId"), is(0));
    assertThat(Database.getTableRowFor(users, "id", 1000), nullValue());
    assertThat(Database.getTableRowsFor(users, "domainId", 0).size(),
        is(USERS_IN_COMMON_DATA_SET));
  }
}
