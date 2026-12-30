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
package org.silverpeas.core.admin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.admin.user.dao.UserDAO;
import org.silverpeas.core.admin.user.model.UserDetail;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.util.concurrent.Future;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Tests that the JDBC connection from a same or a graph of managed transactions is always the
 * same, but it can be distinct from another transaction. In order to ensure the connection in a
 * stopped transaction isn't reused by another transaction, the transactional operations are
 * executed in different threads.
 * @author mmoquillon
 */
@IntegrationTest
@ModifiesData(value = "test-usersandgroups-dataset.sql", emptyDatabase = true)
class TransactionConnectionIT extends AbstractTransactionIntegrationTest {

  @Inject
  private UserDAO userDAO;

  @Resource
  private ManagedScheduledExecutorService executor;

  @BeforeEach
  void before() {
    assertThat(userDAO, notNullValue());
    assertThat(executor, notNullValue());
  }

  @Test
  void test() throws Exception {
    TransactionTestService test = getTestService();
    Future<Connection> connection1 = executor.submit(test::transaction1);
    Future<Connection> connection2 = executor.submit(test::transaction1);
    assertThat(connection1.get(), not(connection2.get()));
  }

  @Test
  void testWithoutTransactionalRootMethod() throws Exception {
    UserDetail user;
    try (Connection connection = DBUtil.openConnection()) {
      user = userDAO.getUserById(connection, "1");
      assertThat(user, notNullValue());
    }

    TransactionTestService test = getTestService();
    //noinspection resource
    test.transaction2(user);

    try (Connection connection = DBUtil.openConnection()) {
      user = userDAO.getUserById(connection, "1");
      assertThat(user.getFirstName(), is("MOOZER"));
      assertThat(user.getLastName(), is("KILLER"));
    }
  }

  TransactionTestService getTestService() {
    return ServiceProvider.getService(TransactionNotSingletonTestServiceImpl.class);
  }
}
