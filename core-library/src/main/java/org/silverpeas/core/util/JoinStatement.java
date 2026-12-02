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
package org.silverpeas.core.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * This is the data structure that represents one part of a Join Statement
 */
public class JoinStatement {
  private String sTable = "";
  private String sWhere = "";
  private List<Object> whereParameters = Collections.emptyList();
  private List<String> alTables = null;
  private List<String> alKeys = null;

  public JoinStatement() {
    // nothing to initialize: the statement is built with the setters
  }

  public void setTable(String sGivenTable) {
    sTable = sGivenTable;
  }

  public void setTables(List<String> alGivenTables) {
    alTables = alGivenTables;
  }

  public List<String> getTables() {
    return alTables;
  }

  public String getTable(int position) {
    if (alTables != null) {
      return alTables.get(position);
    }
    return sTable;
  }

  public void setJoinKeys(List<String> alGivenJoinKey) {
    this.alKeys = alGivenJoinKey;
  }

  public List<String> getJoinKeys() {
    return this.alKeys;
  }

  public String getJoinKey(int position) {
    return alKeys.get(position);
  }

  public void setWhere(String sGivenWhere) {
    setWhere(sGivenWhere, Collections.emptyList());
  }

  /**
   * Sets the where clause with a placeholder for each of the specified values. The values are
   * never written into the clause: they are bound to the placeholders when the statement is
   * executed.
   * @param sGivenWhere a where clause with a placeholder for each parameter.
   * @param parameters the values of the parameters, in the order of their placeholders.
   */
  public void setWhere(String sGivenWhere, List<Object> parameters) {
    sWhere = sGivenWhere;
    whereParameters = new ArrayList<>(parameters);
  }

  /**
   * Gets the values of the parameters of the where clause, in the order of their placeholders.
   * @return an unmodifiable list of the values of the parameters of the where clause.
   */
  public List<Object> getWhereParameters() {
    return Collections.unmodifiableList(whereParameters);
  }

  public String getWhere() {
    return sWhere;
  }
}
