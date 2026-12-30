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

import org.dbunit.database.DatabaseConnection;
import org.dbunit.dataset.DataSetException;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.silverpeas.kernel.logging.SilverLogger;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The database of Silverpeas as the integration tests access it directly, to check what the
 * tested code has persisted or to act on the data outside the code under test. The connections
 * it opens are closed after the test.
 *
 * @author mmoquillon
 */
public final class Database {

  private static final List<Connection> openedConnections = new ArrayList<>();

  private Database() {
  }

  /**
   * Opens a connection to the database, closed at the end of the test if not already done: the
   * test doesn't have to close it. It can be opened by another thread than the one running the
   * test.
   *
   * @return a new connection to the database.
   * @throws SQLException if the connection cannot be opened.
   */
  public static Connection openConnection() throws SQLException {
    Connection connection = TestDatabase.getDataSource().getConnection();
    synchronized (openedConnections) {
      openedConnections.add(connection);
    }
    return connection;
  }

  /**
   * Gets the data actually in the database, to check what the tested code has persisted.
   *
   * @param connection a connection to the database.
   * @return the actual data set.
   */
  public static IDataSet getActualDataSet(Connection connection) {
    try {
      return new DatabaseConnection(connection).createDataSet();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Gets the single row of the specified table whose column has the given value.
   *
   * @param table a table of an actual data set.
   * @param columnName the name of a column of the table.
   * @param value the value of the column.
   * @return the row or null if no row or several ones have this value.
   */
  public static TableRow getTableRowFor(ITable table, String columnName, Object value) {
    List<TableRow> rows = getTableRowsFor(table, columnName, value);
    return rows.size() == 1 ? rows.get(0) : null;
  }

  /**
   * Gets the rows of the specified table whose column has the given value.
   *
   * @param table a table of an actual data set.
   * @param columnName the name of a column of the table.
   * @param value the value of the column.
   * @return the rows having this value.
   */
  public static List<TableRow> getTableRowsFor(ITable table, String columnName, Object value) {
    return IntStream.range(0, table.getRowCount())
        .mapToObj(i -> new TableRow(table, i))
        .filter(row -> value.equals(row.getValue(columnName)))
        .toList();
  }

  /**
   * Closes the connections opened for the test that has just run.
   */
  static void closeConnections() {
    synchronized (openedConnections) {
      for (Connection connection : openedConnections) {
        try {
          connection.close();
        } catch (SQLException e) {
          SilverLogger.getLogger(Database.class).warn(e.getMessage(), e);
        }
      }
      openedConnections.clear();
    }
  }

  /**
   * A row of a table of an actual data set.
   *
   * @param table the table.
   * @param index the index of the row in the table.
   */
  public record TableRow(ITable table, int index) {

    public Object getValue(String columnName) {
      try {
        return table.getValue(index, columnName);
      } catch (DataSetException e) {
        throw new IllegalStateException(e);
      }
    }

    public String getString(String columnName) {
      return getValue(columnName) instanceof String value ? value : null;
    }

    public Date getDate(String columnName) {
      return getValue(columnName) instanceof Date value ? value : null;
    }

    public Integer getInteger(String columnName) {
      return getValue(columnName) instanceof Number value ? value.intValue() : null;
    }

    public Long getLong(String columnName) {
      return getValue(columnName) instanceof Number value ? value.longValue() : null;
    }
  }
}
