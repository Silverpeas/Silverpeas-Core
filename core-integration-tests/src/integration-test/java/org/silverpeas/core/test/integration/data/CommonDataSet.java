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

/**
 * Some data of the common data set the integration tests refer to: see
 * {@code common-data/data-set/admin.sql} for the whole data set.
 *
 * @author mmoquillon
 */
public final class CommonDataSet {

  /**
   * A user with a simple access, reader of the spaces 1 and 1.1.
   */
  public static final String HOMER = "4";
  /**
   * The API token of {@link #HOMER}, to authenticate him in the calls of the REST web services.
   */
  public static final String HOMER_API_TOKEN = "cf2c6a0a4cbb4bb4a1d4a6d1e8f5b4c4";
  /**
   * A user with a simple access, member of the group 1 and manager of the space 1.
   */
  public static final String HAMMETT = "3";
  /**
   * The API token of {@link #HAMMETT}, to authenticate him in the calls of the REST web services.
   */
  public static final String HAMMETT_API_TOKEN = "5d1f3b5e8a0c4e2f9b7d6c4a2e0f8b6d";

  private CommonDataSet() {
  }
}
