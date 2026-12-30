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
package org.silverpeas.core.contribution.publication.service;

import org.apache.commons.io.IOUtils;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.contribution.publication.dao.QueryStringFactory;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.test.integration.IntegrationTest;
import org.silverpeas.core.util.Charsets;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.silverpeas.core.contribution.publication.dao.QueryStringFactory.*;

/**
 * @author Yohann Chastagnier
 */
@IntegrationTest
class QueryStringFactoryIT {

  private final String TABLE_NAME = "SB_Publication_Publi";
  private final String USER_ID = "USER_ID";
  private final int NB_EXECUTIONS = 5;

  @Test
  void testGetSelectByFatherPK_1() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      assertQuery(getSelectByFatherPK(TABLE_NAME, false, null), "testGetSelectByFatherPK_false");
      assertQuery(getSelectByFatherPK(TABLE_NAME, false, USER_ID),
          "testGetSelectByFatherPK_false_userId");
      assertQuery(getSelectByFatherPK(TABLE_NAME, true, null), "testGetSelectByFatherPK_true");
      assertQuery(getSelectByFatherPK(TABLE_NAME, true, USER_ID),
          "testGetSelectByFatherPK_true_userId");
    }
  }

  @Test
  void testGetSelectByFatherPK_2() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      assertQuery(getSelectByFatherPK(TABLE_NAME, true, null), "testGetSelectByFatherPK_true");
      assertQuery(getSelectByFatherPK(TABLE_NAME, true, USER_ID),
          "testGetSelectByFatherPK_true_userId");
      assertQuery(getSelectByFatherPK(TABLE_NAME, false, null), "testGetSelectByFatherPK_false");
      assertQuery(getSelectByFatherPK(TABLE_NAME, false, USER_ID),
          "testGetSelectByFatherPK_false_userId");
    }
  }

  @Test
  void testGetSelectByFatherPK_3() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      final String query = getSelectByFatherPK(TABLE_NAME);
      assertThat(query, is(getSelectByFatherPK(TABLE_NAME, true, null)));
      assertQuery(query, "testGetSelectByFatherPK_true");
    }
  }

  @Test
  void testGetSelectNotInFatherPK() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      assertQuery(getSelectNotInFatherPK(TABLE_NAME), "testGetSelectNotInFatherPK");
    }
  }

  @Test
  void testGetLoadRow() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      assertQuery(getLoadRow(TABLE_NAME), "testGetLoadRow");
    }
  }

  @Test
  void testGetSelectByName() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      assertQuery(getSelectByName(), "testGetSelectByName");
    }
  }

  @Test
  void testGetSelectByNameAndNodeId() throws Exception {
    for (int i = 0; i < NB_EXECUTIONS; i++) {

      assertQuery(getSelectByNameAndNodeId(), "testGetSelectByNameAndNodeId");
    }
  }

  private void assertQuery(final String query,
      final String fileNameContainingExpectedQueryStructureResult) throws Exception {
    assertQueryStructure(query, fileNameContainingExpectedQueryStructureResult);
    assertQueryExecution(query);
  }

  private void assertQueryStructure(final String query,
      final String fileNameContainingExpectedQueryResult) throws Exception {
    try (var input = this.getClass()
        .getClassLoader()
        .getResourceAsStream("org/silverpeas/core/contribution/publication/service/" +
            fileNameContainingExpectedQueryResult + ".txt")) {
      assertThat(input, notNullValue());
      assertThat(
          query.trim().replaceAll(" {2,}", " "), is(IOUtils.toString(input, Charsets.UTF_8)
              .trim()
              .replaceAll("[\r\n]", "")));
    }
  }

  private void assertQueryExecution(final String query) throws Exception {
    try (Connection connection = DBUtil.openConnection();
         PreparedStatement prepStmt = connection.prepareStatement(query)) {
      String lastQueryPart = "";
      int paramCount = 1;
      final String dummyString = "dummyString";
      for (final String queryPart : query.split(" ")) {
        if (queryPart.replaceAll("[.a-zA-Z]", "").isEmpty()) {
          lastQueryPart = queryPart;
        } else if (queryPart.equals("?")) {
          if (lastQueryPart.toLowerCase().endsWith("nodeid") || lastQueryPart.toLowerCase().
              endsWith("pubid")) {
            prepStmt.setInt(paramCount++, -1);
          } else {
            prepStmt.setString(paramCount++, dummyString + paramCount);
          }
        }
      }

      try (ResultSet rs = prepStmt.executeQuery()) {
        assertThat(rs, Matchers.notNullValue());
      }
    }
  }
}
