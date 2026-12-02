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
import org.silverpeas.core.util.JoinStatement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Unit tests on the SQL statements of the classification engine: the values of the positions,
 * of the search criteria and the identifiers of the component instances are never written into
 * the SQL statements but are passed as parameters of them.
 *
 * @author mmoquillon
 */
class SQLStatementTest {

  private static final String VALUE = "/0/1/";
  private static final String OTHER_VALUE = "/0/2/";
  private static final String INSTANCE_ID = "kmelia1";
  private static final String TODAY = "2026/12/02";
  private static final int SILVER_OBJECT_ID = 20;
  private static final int POSITION_ID = 6;

  private final SQLStatement sqlStatement = new SQLStatement();

  @Test
  void theValuesOfAPositionToClassifyAreParameters() {
    ParameterizedSql sql = sqlStatement.buildClassifyStatement(SILVER_OBJECT_ID,
        aPosition(valueOnAxis(1, VALUE), valueOnAxis(3, OTHER_VALUE)), POSITION_ID);
    assertThat(sql.getSql(), is("INSERT INTO SB_ClassifyEngine_Classify " +
        "(PositionId, ObjectId, Axis1, Axis3) VALUES (?, ?, ?, ?)"));
    assertThat(sql.getParameters(), contains(POSITION_ID, SILVER_OBJECT_ID, VALUE, OTHER_VALUE));
  }

  @Test
  void theValuesOfAPositionToFindAreParameters() {
    ParameterizedSql sql = sqlStatement.buildVerifyStatement(SILVER_OBJECT_ID,
        aPosition(valueOnAxis(0, VALUE), valueOnAxis(2, OTHER_VALUE)));
    assertThat(sql.getSql(), not(containsString("'")));
    assertThat(sql.getSql(), allOf(
        startsWith("SELECT PositionId FROM SB_ClassifyEngine_Classify WHERE (Axis0 = ? AND " +
            "Axis1 = NULL AND Axis2 = ? AND Axis3 = NULL AND "),
        endsWith("Axis49 = NULL) AND ObjectId = ?")));
    assertThat(sql.getParameters(), contains(VALUE, OTHER_VALUE, SILVER_OBJECT_ID));
  }

  @Test
  void theValuesOfAPositionToUpdateAreParameters() {
    Position<Value> position = aPosition(valueOnAxis(0, VALUE), valueOnAxis(2, OTHER_VALUE));
    position.setPositionId(POSITION_ID);
    ParameterizedSql sql = sqlStatement.buildUpdateByPositionIdStatement(position);
    assertThat(sql.getSql(), is("UPDATE SB_ClassifyEngine_Classify SET PositionId = ?, " +
        "Axis0 = ?, Axis1 = ?, Axis2 = ? WHERE PositionId = ?"));
    assertThat(sql.getParameters(),
        contains(POSITION_ID, VALUE, null, OTHER_VALUE, POSITION_ID));
  }

  @Test
  void aNoValueInAPositionToUpdateIsTheNullValue() {
    Position<Value> position = aPosition(valueOnAxis(1, "-"));
    position.setPositionId(POSITION_ID);
    ParameterizedSql sql = sqlStatement.buildUpdateByPositionIdStatement(position);
    assertThat(sql.getSql(), is("UPDATE SB_ClassifyEngine_Classify SET PositionId = ?, " +
        "Axis0 = ?, Axis1 = ? WHERE PositionId = ?"));
    assertThat(sql.getParameters(), contains(POSITION_ID, null, null, POSITION_ID));
  }

  @Test
  void theValueToUpdateInAllThePositionsOfAnObjectIsAParameter() {
    ParameterizedSql sql =
        sqlStatement.buildUpdateByObjectIdStatement(new Value(4, VALUE), SILVER_OBJECT_ID);
    assertThat(sql.getSql(), is("UPDATE SB_ClassifyEngine_Classify SET Axis4 = ? " +
        "WHERE ObjectId = ? AND Axis4 IS NOT NULL"));
    assertThat(sql.getParameters(), contains(VALUE, SILVER_OBJECT_ID));
  }

  @Test
  void theReplacedValuesAreParameters() {
    ParameterizedSql sql =
        sqlStatement.buildReplaceValuesStatement(new Value(2, VALUE), new Value(2, OTHER_VALUE));
    assertThat(sql.getSql(),
        is("UPDATE SB_ClassifyEngine_Classify SET Axis2 = ? WHERE (Axis2 = ?)"));
    assertThat(sql.getParameters(), contains(OTHER_VALUE, VALUE));

    sql = sqlStatement.buildReplaceValuesStatement(new Value(2, null), new Value(2, null));
    assertThat(sql.getSql(),
        is("UPDATE SB_ClassifyEngine_Classify SET Axis2 = NULL WHERE (Axis2 IS NULL)"));
    assertThat(sql.getParameters(), empty());
  }

  @Test
  void theCriteriaAndTheInstancesOfASearchAreParametersAfterTheOnesOfTheContents() {
    JoinStatement contents = new JoinStatement();
    contents.setTables(List.of("SB_ContentManager_Content"));
    contents.setJoinKeys(List.of("silverContentId"));
    contents.setWhere(" CMC.authorId = ? ", List.of(2));
    ParameterizedSql sql = sqlStatement.buildFindByCriteriasStatementByJoin(
        criteria(new Criteria(1, VALUE)), List.of(INSTANCE_ID, "kmelia2"), contents, TODAY, true,
        true);
    assertThat(sql.getSql(), not(containsString("'")));
    assertThat(sql.getSql(), allOf(
        containsString("CMI.componentId IN (?, ?)"),
        containsString(" AND  CMC.authorId = ? "),
        containsString("(Axis1 LIKE ?)"),
        containsString("(? between CMC.beginDate AND CMC.endDate)")));
    assertThat(sql.getParameters(), contains(INSTANCE_ID, "kmelia2", 2, VALUE + "%", TODAY));

    sql = sqlStatement.buildFindByCriteriasStatementByJoin(criteria(new Criteria(1, VALUE)),
        List.of(), contents, TODAY, false, false);
    assertThat(sql.getSql(), containsString("(Axis1 = ?)"));
    assertThat(sql.getParameters(), contains(2, VALUE, TODAY));
  }

  @Test
  void theCriteriaAndTheInstancesOfAPertinentAxisAreParameters() {
    ParameterizedSql sql = sqlStatement.buildGetPertinentAxisStatementByJoin(
        criteria(new Criteria(1, VALUE)), 2, OTHER_VALUE, List.of(INSTANCE_ID), TODAY);
    assertThat(sql.getSql(), not(containsString("'")));
    assertThat(sql.getSql(), allOf(containsString("CMI.componentId IN (?)"),
        containsString("(CEC.Axis1 LIKE ?)"), containsString("(CEC.Axis2 LIKE ?)")));
    assertThat(sql.getParameters(),
        contains(INSTANCE_ID, VALUE + "%", TODAY, OTHER_VALUE + "%"));

    sql = sqlStatement.buildGetPertinentAxisStatementByJoin(null, 2, "", List.of(), TODAY);
    assertThat(sql.getSql(), containsString("(CEC.Axis2 IS NOT NULL)"));
    assertThat(sql.getParameters(), contains(TODAY));
  }

  @Test
  void theCriteriaAndTheInstancesOfPertinentValuesAreParameters() {
    ParameterizedSql sql = sqlStatement.buildGetPertinentValueByJoinStatement(
        criteria(new Criteria(1, VALUE)), 2, List.of(INSTANCE_ID), TODAY);
    assertThat(sql.getSql(), not(containsString("'")));
    assertThat(sql.getSql(), endsWith("GROUP BY CEC.Axis2"));
    assertThat(sql.getParameters(), contains(INSTANCE_ID, VALUE + "%", TODAY));
  }

  @Test
  void theCriteriaAndTheInstancesOfObjectValuePairsAreParameters() {
    ParameterizedSql sql = sqlStatement.buildGetObjectValuePairsByJoinStatement(
        criteria(new Criteria(1, VALUE)), 2, List.of(INSTANCE_ID), TODAY, true);
    assertThat(sql.getSql(), not(containsString("'")));
    assertThat(sql.getSql(), endsWith(" AND (CMC.isVisible = 1 )"));
    assertThat(sql.getParameters(), contains(INSTANCE_ID, VALUE + "%", TODAY));
  }

  @Test
  void theInstancesOfTheClassifiedObjectsAreParameters() {
    ParameterizedSql sql =
        sqlStatement.buildFindObjectsInInstancesStatement(List.of(INSTANCE_ID, "kmelia2"));
    assertThat(sql.getSql(), not(containsString("'")));
    assertThat(sql.getSql(), containsString("componentid IN (?, ?)"));
    assertThat(sql.getParameters(), contains(INSTANCE_ID, "kmelia2"));
  }

  private static Value valueOnAxis(final int physicalAxisId, final String value) {
    Value aValue = new Value(physicalAxisId + 100, value);
    aValue.setPhysicalAxisId(physicalAxisId);
    return aValue;
  }

  private static Position<Value> aPosition(final Value... values) {
    return new Position<>(new ArrayList<>(Arrays.asList(values)));
  }

  private static List<Criteria> criteria(final Criteria... criteria) {
    return new ArrayList<>(Arrays.asList(criteria));
  }
}
