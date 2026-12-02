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

import org.silverpeas.core.util.JoinStatement;
import org.silverpeas.kernel.util.StringUtil;

import java.util.List;

class SQLStatement {

  private static final String INSTANCES_TABLE = "SB_ContentManager_Instance";
  private static final String CLASSIFICATION_TABLE = "SB_ClassifyEngine_Classify";
  private static final String POSITION_ID_COLUMN = "PositionId";
  private static final String SILVEROBJECT_ID_COLUMN = "ObjectId";
  private static final String AXIS_COLUMN = "Axis";
  private static final int AXIS_MAX_NUMBER = 49;
  private static final String SELECT = "SELECT ";
  private static final String FROM = " FROM ";
  private static final String AND = " AND ";
  private static final String WHERE = " WHERE ";
  private static final String UPDATE = "UPDATE ";
  private static final String SET = " SET ";
  private static final String DELETE_FROM = "DELETE FROM ";
  private static final String AND_CEC = " AND CEC.";
  private static final String CMI_COMPONENT_ID_IN = "CMI.componentId IN (";
  private static final String LIKE = " LIKE ";
  private static final String NO_VALUE = "-";
  private static final String AND_CMC_IS_VISIBLE = " AND (CMC.isVisible = 1 )";
  private static final String GROUP_BY_CEC = " GROUP BY CEC.";
  private static final String IS_NULL = " IS NULL)";
  private static final String AND_BLOCK_CEC = " AND (CEC.";
  private static final String IS_NOT_NULL = " IS NOT NULL)";
  private static final String CEC = " CEC, ";
  private static final String EQUAL_CMC_SILVER_CONTENT_ID = " = CMC.silverContentId ";

  // Load registered axis
  public String buildLoadRegisteredAxisStatement() {
    return "SELECT * FROM " + CLASSIFICATION_TABLE +
        WHERE + "(" + POSITION_ID_COLUMN + " = -1)";
  }

  // Register an axis
  public String buildRegisterAxisStatement(int nNextAvailableAxis,
      int nLogicalAxisId) {
    return UPDATE + CLASSIFICATION_TABLE + SET +
        AXIS_COLUMN + nNextAvailableAxis + " = " + nLogicalAxisId +
        WHERE + "(" + POSITION_ID_COLUMN + " = -1)";
  }

  // Unregister an axis
  public String buildUnregisterAxisStatement(int nAxisId) {
    return UPDATE + CLASSIFICATION_TABLE + SET +
        AXIS_COLUMN + nAxisId + " = -1 WHERE " + POSITION_ID_COLUMN + " = -1";
  }

  // Build the SQL statement to classify the object
  public <T extends Value> ParameterizedSql buildClassifyStatement(int nSilverObjectId,
      Position<T> position, int nNextPositionId) {
    List<T> alValues = position.getValues();
    ParameterizedSql sql = new ParameterizedSql()
        .append("INSERT INTO ").append(CLASSIFICATION_TABLE).append(" (")
        .append(POSITION_ID_COLUMN).append(", ").append(SILVEROBJECT_ID_COLUMN);
    for (T aValue : alValues) {
      sql.append(", ").append(AXIS_COLUMN).append(aValue.getPhysicalAxisId());
    }
    sql.append(") VALUES (").parameter(nNextPositionId).append(", ").parameter(nSilverObjectId);
    for (T aValue : alValues) {
      sql.append(", ").parameter(aValue.getValue());
    }
    return sql.append(")");
  }

  // Build the SQL statement to get a position
  public <T extends Value> ParameterizedSql buildVerifyStatement(int nSilverObjectId,
      Position<T> position) {
    List<T> alValues = position.getValues();
    ParameterizedSql sql = new ParameterizedSql()
        .append(SELECT).append(POSITION_ID_COLUMN).append(FROM).append(CLASSIFICATION_TABLE);

    // Put the values for the concerning axis, put null for the other non-valued axis
    sql.append(WHERE).append("(");
    for (int axis = 0; axis <= AXIS_MAX_NUMBER; axis++) {
      Value foundValue = null;
      for (T aValue : alValues) {
        if (aValue.getPhysicalAxisId() == axis) {
          foundValue = aValue;
          break;
        }
      }
      sql.append(AXIS_COLUMN).append(axis).append(" = ");
      if (foundValue != null) {
        sql.parameter(foundValue.getValue());
      } else {
        sql.append("NULL");
      }
      if (axis < AXIS_MAX_NUMBER) {
        sql.append(AND);
      }
    }
    return sql.append(")").append(AND).append(SILVEROBJECT_ID_COLUMN).append(" = ")
        .parameter(nSilverObjectId);
  }

  // Build the SQL statement to remove the object
  public String buildRemoveSilverObjectStatement(int nSilverObjectId) {
    return DELETE_FROM + CLASSIFICATION_TABLE +
        WHERE + "(" + SILVEROBJECT_ID_COLUMN + "=" + nSilverObjectId + ")";
  }

  // Build the SQL statement to remove the object
  public String buildRemoveByPositionIdStatement(int nPositionId) {
    return DELETE_FROM + CLASSIFICATION_TABLE +
        WHERE + "(" + POSITION_ID_COLUMN + "=" + nPositionId + ")";
  }

  // Update a Position with the given one for the given SilverObjectId: the axis before the last
  // valued one in the position and without any value in it are set to null.
  public <T extends Value> ParameterizedSql buildUpdateByPositionIdStatement(
      Position<T> newPosition) {
    ParameterizedSql sql = new ParameterizedSql()
        .append(UPDATE).append(CLASSIFICATION_TABLE).append(SET)
        .append(POSITION_ID_COLUMN).append(" = ").parameter(newPosition.getPositionId());
    List<T> allValues = newPosition.getValues();
    int valuesTakenInCharge = 0;
    for (int axisId = 0; axisId < AXIS_MAX_NUMBER && valuesTakenInCharge < allValues.size();
         axisId++) {
      String value = null;
      for (T aValue : allValues) {
        if (aValue.getPhysicalAxisId() == axisId) {
          value = aValue.getValue();
          valuesTakenInCharge++;
          break;
        }
      }
      sql.append(", ").append(AXIS_COLUMN).append(axisId).append(" = ")
          .parameter(NO_VALUE.equals(value) ? null : value);
    }
    return sql.append(WHERE).append(POSITION_ID_COLUMN).append(" = ")
        .parameter(newPosition.getPositionId());
  }

  // Update several Positions for the given SilverObjectId
  // only if the value is invariant
  // add by SAN
  public ParameterizedSql buildUpdateByObjectIdStatement(Value value, int nSilverObjectId) {
    return new ParameterizedSql()
        .append(UPDATE).append(CLASSIFICATION_TABLE)
        .append(SET).append(AXIS_COLUMN).append(value.getAxisId()).append(" = ")
        .parameter(value.getValue())
        .append(WHERE).append(SILVEROBJECT_ID_COLUMN).append(" = ").parameter(nSilverObjectId)
        .append(AND).append(AXIS_COLUMN).append(value.getAxisId()).append(" IS NOT NULL");
  }

  public ParameterizedSql buildFindByCriteriasStatementByJoin(List<Criteria> alCriterias,
      List<String> instanceIds, JoinStatement joinStatementContent,
      String todayFormatted, boolean recursiveSearch, boolean visibilitySensitive) {
    String contentMgr = joinStatementContent.getTable(0);
    String contentMgrKey = joinStatementContent.getJoinKey(0);

    ParameterizedSql sql = new ParameterizedSql()
        .append(" SELECT CEC.").append(SILVEROBJECT_ID_COLUMN).append(FROM)
        .append(CLASSIFICATION_TABLE).append(" CEC,").append(INSTANCES_TABLE).append(" CMI,")
        .append(contentMgr).append(" CMC")
        .append(WHERE).append(" CMC.contentInstanceId = CMI.instanceId")
        .append(AND_CEC).append(SILVEROBJECT_ID_COLUMN).append(" = CMC.").append(contentMgrKey);
    inInstances(sql, instanceIds);

    // works on the content statement
    String whereClause = joinStatementContent.getWhere();
    if (StringUtil.isDefined(whereClause)) {
      sql.append(AND).append(whereClause, joinStatementContent.getWhereParameters());
    }

    // criteres
    for (Criteria alCriteria : alCriterias) {
      if (alCriteria.getValue() != null) {
        sql.append(" AND (").append(AXIS_COLUMN).append(alCriteria.getAxisId());
        if (recursiveSearch) {
          sql.append(LIKE).parameter(alCriteria.getValue() + "%");
        } else {
          sql.append(" = ").parameter(alCriteria.getValue());
        }
        sql.append(")");
      }
    }

    // Set the visibility constraints --> en faire une fonction
    visibleAt(sql, todayFormatted);
    if (visibilitySensitive) {
      sql.append(AND_CMC_IS_VISIBLE);
    }

    return sql.append(GROUP_BY_CEC).append(SILVEROBJECT_ID_COLUMN);
  }

  // Build the SQL statement to find the objects classified in the given component instances
  public ParameterizedSql buildFindObjectsInInstancesStatement(List<String> instanceIds) {
    return new ParameterizedSql()
        .append("select * from sb_classifyengine_classify where objectid in ")
        .append("(select silvercontentid from sb_contentmanager_content, " +
            "sb_contentmanager_instance where contentinstanceid in ")
        .append("(select instanceid from sb_contentmanager_instance where componentid IN (")
        .parameters(instanceIds)
        .append(")))");
  }

  // Build the SQL statement to find the objects
  public String buildFindBySilverObjectIdStatement(int nSilverObjectId) {
    return "SELECT * FROM " + CLASSIFICATION_TABLE +
        WHERE + "(" + SILVEROBJECT_ID_COLUMN + "=" +
        nSilverObjectId + ")";
  }

  // Remove the values on all the positions of the given axis
  public String buildRemoveAllPositionValuesStatement(int nAxisId) {
    return UPDATE + CLASSIFICATION_TABLE + SET +
        AXIS_COLUMN +
        nAxisId + " = null WHERE NOT " + POSITION_ID_COLUMN + " = -1";
  }

  // Return the positionId of all the deleted empty positions
  public String buildGetEmptyPositionsStatement(int nbMaxAxis) {
    StringBuilder sSQLStatement = new StringBuilder(1000);
    sSQLStatement.append(SELECT).append(POSITION_ID_COLUMN).append(FROM).append(
        CLASSIFICATION_TABLE).append(WHERE);
    return setAxisPositionAsNull(sSQLStatement, nbMaxAxis);
  }

  private String setAxisPositionAsNull(StringBuilder sSQLStatement, int nbMaxAxis) {
    for (int nI = 0; nI < nbMaxAxis; nI++) {
      sSQLStatement.append("(").append(AXIS_COLUMN).append(nI).append(
          IS_NULL);
      if (nI < nbMaxAxis - 1) {
        sSQLStatement.append(AND);
      }
    }

    return sSQLStatement.toString();
  }

  // Remove all the positions with all the values at null
  public String buildRemoveEmptyPositionsStatement(int nbMaxAxis) {
    StringBuilder sSQLStatement = new StringBuilder(1000);
    sSQLStatement.append(DELETE_FROM).append(CLASSIFICATION_TABLE).append(
        WHERE);
    return setAxisPositionAsNull(sSQLStatement, nbMaxAxis);
  }

  // Replace the oldValue with the newValue
  public ParameterizedSql buildReplaceValuesStatement(Value oldValue, Value newValue) {
    ParameterizedSql sql = new ParameterizedSql()
        .append(UPDATE).append(CLASSIFICATION_TABLE).append(SET)
        .append(AXIS_COLUMN).append(newValue.getAxisId()).append(" = ");
    if (newValue.getValue() != null) {
      sql.parameter(newValue.getValue());
    } else {
      sql.append("NULL");
    }

    sql.append(WHERE).append("(").append(AXIS_COLUMN).append(oldValue.getAxisId());
    if (oldValue.getValue() != null) {
      sql.append(" = ").parameter(oldValue.getValue()).append(")");
    } else {
      sql.append(IS_NULL);
    }
    return sql;
  }

  // Get the pertinent Axis corresponding to the criterias
  public ParameterizedSql buildGetPertinentAxisStatementByJoin(
      List<? extends Criteria> alCriterias, int nAxisId, String sRootValue,
      List<String> instanceIds, String todayFormatted) {
    ParameterizedSql sql = new ParameterizedSql()
        .append("SELECT COUNT(DISTINCT CEC.").append(SILVEROBJECT_ID_COLUMN).append(")")
        .append(FROM).append(CLASSIFICATION_TABLE).append(CEC).append(INSTANCES_TABLE)
        .append(" CMI, SB_ContentManager_Content CMC ")
        .append(" WHERE CMC.contentInstanceId").append(" = CMI.instanceId")
        .append(AND_CEC).append(SILVEROBJECT_ID_COLUMN).append(EQUAL_CMC_SILVER_CONTENT_ID);
    inInstances(sql, instanceIds);
    if (alCriterias != null) {
      startingWith(sql, alCriterias);
    }

    // Set the visibility constraints --> en faire une fonction
    visibleAt(sql, todayFormatted);
    sql.append(AND_CMC_IS_VISIBLE);

    // Set the pertinent axiom
    sql.append(AND_BLOCK_CEC).append(AXIS_COLUMN).append(nAxisId);
    if (sRootValue.isEmpty()) {
      sql.append(IS_NOT_NULL);
    } else {
      sql.append(LIKE).parameter(sRootValue + "%").append(")");
    }
    return sql;
  }

  // Get the pertinent Value corresponding to the criterias
  public ParameterizedSql buildGetPertinentValueByJoinStatement(List<Criteria> alCriterias,
      int nAxisId, List<String> instanceIds, String todayFormatted) {
    ParameterizedSql sql = new ParameterizedSql()
        .append("SELECT COUNT(DISTINCT CEC.").append(SILVEROBJECT_ID_COLUMN).append("), CEC.")
        .append(AXIS_COLUMN).append(nAxisId)
        .append(FROM).append(CLASSIFICATION_TABLE).append(CEC).append(INSTANCES_TABLE)
        .append(" CMI, SB_ContentManager_Content CMC ")
        .append(" WHERE CMC.contentInstanceId").append(" = CMI.instanceId")
        .append(AND_CEC).append(SILVEROBJECT_ID_COLUMN).append(EQUAL_CMC_SILVER_CONTENT_ID);
    completeStatement(sql, instanceIds, alCriterias, nAxisId, todayFormatted, true);

    // Group By
    return sql.append(GROUP_BY_CEC).append(AXIS_COLUMN).append(nAxisId);
  }

  public ParameterizedSql buildGetObjectValuePairsByJoinStatement(List<Criteria> alCriterias,
      int nAxisId, List<String> instanceIds, String todayFormatted, boolean visibilitySensitive) {
    ParameterizedSql sql = new ParameterizedSql()
        .append("SELECT CMC.internalContentId").append(", CEC.").append(AXIS_COLUMN)
        .append(nAxisId).append(", CMI.componentId")
        .append(FROM).append(CLASSIFICATION_TABLE).append(CEC)
        .append(" SB_ContentManager_Content CMC, SB_ContentManager_Instance CMI ")
        .append(" WHERE CEC.").append(SILVEROBJECT_ID_COLUMN).append(EQUAL_CMC_SILVER_CONTENT_ID)
        .append(" AND CMC.contentInstanceId").append(" = CMI.instanceId ");
    completeStatement(sql, instanceIds, alCriterias, nAxisId, todayFormatted,
        visibilitySensitive);
    return sql;
  }

  private static void completeStatement(ParameterizedSql sql, List<String> instanceIds,
      List<Criteria> alCriterias, int nAxisId, String todayFormatted,
      boolean visibilitySensitive) {
    inInstances(sql, instanceIds);
    startingWith(sql, alCriterias);

    // Set the pertinent axiom
    sql.append(AND_BLOCK_CEC).append(AXIS_COLUMN).append(nAxisId).append(IS_NOT_NULL);

    // Set the visibility constraints --> en faire une fonction
    visibleAt(sql, todayFormatted);
    if (visibilitySensitive) {
      sql.append(AND_CMC_IS_VISIBLE);
    }
  }

  private static void inInstances(ParameterizedSql sql, List<String> instanceIds) {
    if (!instanceIds.isEmpty()) {
      sql.append(AND).append(CMI_COMPONENT_ID_IN).parameters(instanceIds).append(")");
    }
  }

  private static void startingWith(ParameterizedSql sql, List<? extends Criteria> alCriterias) {
    for (Criteria criteria : alCriterias) {
      if (criteria.getValue() != null) {
        sql.append(AND_BLOCK_CEC).append(AXIS_COLUMN).append(criteria.getAxisId()).append(LIKE)
            .parameter(criteria.getValue() + "%").append(")");
      }
    }
  }

  private static void visibleAt(ParameterizedSql sql, String todayFormatted) {
    sql.append(" AND (").parameter(todayFormatted)
        .append(" between CMC.beginDate AND CMC.endDate)");
  }
}
