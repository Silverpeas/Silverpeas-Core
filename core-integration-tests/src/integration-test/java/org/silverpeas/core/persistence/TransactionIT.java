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
package org.silverpeas.core.persistence;

import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.persistence.datasource.OperationContext;
import org.silverpeas.core.persistence.datasource.repository.jpa.JpaEntityServiceTest;
import org.silverpeas.core.persistence.datasource.repository.jpa.model.Person;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.test.integration.data.Database;
import org.silverpeas.core.test.integration.data.ModifiesData;
import org.silverpeas.core.util.ServiceProvider;

import java.sql.Connection;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
@ModifiesData({"/org/silverpeas/core/persistence/datasource/create_table.sql",
    "transaction-data-set.sql"})
class TransactionIT {

  private JpaEntityServiceTest jpaEntityServiceTest;

  @BeforeEach
  void setup() {
    jpaEntityServiceTest = ServiceProvider.getService(JpaEntityServiceTest.class);
    OperationContext.fromUser("0");
  }

  @Test
  void transactionSuccess() throws Exception {
    final Person person = jpaEntityServiceTest.getPersonById("person_1");
    assertThat(person, notNullValue());

    try(Connection connection = Database.openConnection()) {
      IDataSet actualDataSet = Database.getActualDataSet(connection);
      ITable table = actualDataSet.getTable("test_persons");
      int index = getTableIndexForId(table, person.getId());
      assertThat(table.getValue(index, "id"), is("person_1"));
      assertThat(table.getValue(index, "id"), is(person.getId()));
      assertThat(table.getValue(index, "firstName"), is("Hugo"));
      assertThat(table.getValue(index, "firstName"), is(person.getFirstName()));
      assertThat(table.getValue(index, "lastUpdatedBy"), is("1"));
      assertThat(table.getValue(index, "lastUpdatedBy"), is(person.getLastUpdaterId()));
    }

      // Modifying person data
    person.setFirstName("UnknownFirstName");
      Transaction transaction = Transaction.getTransaction();
      transaction.perform(() -> {
        person.lastUpdatedBy("4");
        jpaEntityServiceTest.save(person);
        return null;
      });

    try(Connection connection = Database.openConnection()) {
      IDataSet actualDataSet = Database.getActualDataSet(connection);
      ITable table = actualDataSet.getTable("test_persons");
      int index = getTableIndexForId(table, person.getId());
      assertThat(table.getValue(index, "id"), is("person_1"));
      assertThat(table.getValue(index, "firstName"), is("UnknownFirstName"));
      assertThat(table.getValue(index, "lastUpdatedBy"), is("4"));
    }
  }

  @Test
  void transactionError() throws Exception {
    final Person person = jpaEntityServiceTest.getPersonById("person_1");
    assertThat(person, notNullValue());

    try(Connection connection = Database.openConnection()) {
      IDataSet actualDataSet = Database.getActualDataSet(connection);
      ITable table = actualDataSet.getTable("test_persons");
      int index = getTableIndexForId(table, person.getId());
      assertThat(table.getValue(index, "id"), is("person_1"));
      assertThat(table.getValue(index, "id"), is(person.getId()));
      assertThat(table.getValue(index, "firstName"), is("Hugo"));
      assertThat(table.getValue(index, "firstName"), is(person.getFirstName()));
      assertThat(table.getValue(index, "lastUpdatedBy"), is("1"));
      assertThat(table.getValue(index, "lastUpdatedBy"), is(person.getLastUpdaterId()));
    }

      // Modifying person data
      person.setFirstName("UnknownFirstName");
      boolean exceptionThrown = false;
      try {
        Transaction transaction = Transaction.getTransaction();
        transaction.perform(() -> {
          person.lastUpdatedBy("4");
          jpaEntityServiceTest.save(person);
          jpaEntityServiceTest.flush();
          throw new IllegalArgumentException("ExpectedTransactionError");
        });
      } catch (TransactionRuntimeException e) {
        assertThat(e.getMessage(), is("java.lang.IllegalArgumentException: ExpectedTransactionError"));
        exceptionThrown = true;
      }
      assertThat(exceptionThrown, is(true));

    try(Connection connection = Database.openConnection()) {
      IDataSet actualDataSet = Database.getActualDataSet(connection);
      ITable table = actualDataSet.getTable("test_persons");
      int index = getTableIndexForId(table, person.getId());
      assertThat(table.getValue(index, "id"), is("person_1"));
      assertThat(table.getValue(index, "firstName"), is("Hugo"));
      assertThat(table.getValue(index, "lastUpdatedBy"), is("1"));
    }
  }

  private int getTableIndexForId(ITable table, Object id) throws Exception {
    for (int i = 0; i < table.getRowCount(); i++) {
      if (id.equals(table.getValue(i, "id"))) {
        return i;
      }
    }
    return -1;
  }

}
