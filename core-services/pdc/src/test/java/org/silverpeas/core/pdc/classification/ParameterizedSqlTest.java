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

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the binding of the parameters of a SQL statement.
 *
 * @author mmoquillon
 */
class ParameterizedSqlTest {

  @Test
  void theParametersAreBoundInTheOrderOfTheirPlaceholders() throws SQLException {
    ParameterizedSql sql = new ParameterizedSql()
        .append("SELECT * FROM T WHERE a = ").parameter("x'")
        .append(" AND b IN (").parameters(List.of(1, 2)).append(")")
        .append(" AND c = ? AND d = ?", List.of("y", 3))
        .append(" AND e = ").parameter(null);
    assertThat(sql.getSql(),
        is("SELECT * FROM T WHERE a = ? AND b IN (?, ?) AND c = ? AND d = ? AND e = ?"));
    assertThat(sql.getParameters(), contains("x'", 1, 2, "y", 3, null));

    Connection connection = mock(Connection.class);
    PreparedStatement statement = mock(PreparedStatement.class);
    when(connection.prepareStatement(sql.getSql())).thenReturn(statement);
    assertThat(sql.prepare(connection), sameInstance(statement));
    verify(statement).setObject(1, "x'");
    verify(statement).setObject(2, 1);
    verify(statement).setObject(3, 2);
    verify(statement).setObject(4, "y");
    verify(statement).setObject(5, 3);
    verify(statement).setNull(6, Types.VARCHAR);
  }

  @Test
  void theStatementIsClosedWhenAParameterCannotBeBound() throws SQLException {
    ParameterizedSql sql = new ParameterizedSql().append("SELECT * FROM T WHERE a = ")
        .parameter("x");
    Connection connection = mock(Connection.class);
    PreparedStatement statement = mock(PreparedStatement.class);
    when(connection.prepareStatement(anyString())).thenReturn(statement);
    doThrow(new SQLException("bad")).when(statement).setObject(anyInt(), any());
    assertThrows(SQLException.class, () -> sql.prepare(connection));
    verify(statement).close();
  }
}
