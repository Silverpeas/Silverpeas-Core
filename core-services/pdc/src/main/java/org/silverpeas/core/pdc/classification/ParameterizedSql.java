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
package org.silverpeas.core.pdc.classification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * A SQL statement with the values of its parameters. The values are never written into the SQL
 * statement itself: each of them is represented by a placeholder and bound to it when the
 * statement is prepared.
 *
 * @author mmoquillon
 */
final class ParameterizedSql {

  private final StringBuilder sql = new StringBuilder(1000);
  private final List<Object> parameters = new ArrayList<>();

  /**
   * Appends the specified fragment of SQL. It must never carry a value coming from outside.
   *
   * @param fragment a fragment of SQL.
   * @return itself.
   */
  ParameterizedSql append(final Object fragment) {
    sql.append(fragment);
    return this;
  }

  /**
   * Appends a placeholder for the specified value.
   *
   * @param value the value of the parameter. Null for the SQL NULL value.
   * @return itself.
   */
  ParameterizedSql parameter(final Object value) {
    sql.append("?");
    parameters.add(value);
    return this;
  }

  /**
   * Appends a list of placeholders separated by a comma, one for each of the specified values, as
   * in a SQL IN clause.
   *
   * @param values the values of the parameters.
   * @return itself.
   */
  ParameterizedSql parameters(final Collection<?> values) {
    String separator = "";
    for (Object value : values) {
      sql.append(separator);
      parameter(value);
      separator = ", ";
    }
    return this;
  }

  /**
   * Appends the specified fragment of SQL with its own parameters.
   *
   * @param fragment a fragment of SQL with a placeholder for each of the specified values.
   * @param values the values of the parameters of the fragment.
   * @return itself.
   */
  ParameterizedSql append(final String fragment, final Collection<?> values) {
    sql.append(fragment);
    parameters.addAll(values);
    return this;
  }

  String getSql() {
    return sql.toString();
  }

  List<Object> getParameters() {
    return Collections.unmodifiableList(parameters);
  }

  /**
   * Prepares this statement with the specified connection and binds the values of its
   * parameters.
   *
   * @param connection a connection to the database.
   * @return the prepared statement, ready to be executed. It has to be closed by the caller.
   * @throws SQLException if the statement cannot be prepared.
   */
  PreparedStatement prepare(final Connection connection) throws SQLException {
    PreparedStatement statement = connection.prepareStatement(getSql());
    try {
      for (int i = 0; i < parameters.size(); i++) {
        Object value = parameters.get(i);
        if (value == null) {
          statement.setNull(i + 1, Types.VARCHAR);
        } else {
          statement.setObject(i + 1, value);
        }
      }
      return statement;
    } catch (SQLException e) {
      statement.close();
      throw e;
    }
  }
}
