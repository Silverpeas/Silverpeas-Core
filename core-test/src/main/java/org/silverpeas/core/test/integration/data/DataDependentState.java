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
 * A state of Silverpeas derived from the data in the database, and not refreshed when these data
 * are changed behind the back of Silverpeas, as when the integration tests load their data set or
 * restore the common one: caches, content repositories, and so on. Such a state is then reset by
 * the {@link TestDataExtension} each time the data are changed.
 * <p>
 * The implementations are found with the {@link java.util.ServiceLoader} mechanism: they are
 * declared in a {@code META-INF/services/org.silverpeas.core.test.integration.data.DataDependentState}
 * file of the archive deployed for the integration tests. They are reset in the order of their
 * declaration.
 * </p>
 *
 * @author mmoquillon
 */
public interface DataDependentState {

  /**
   * Resets this state, so that it is computed again from the data in the database.
   */
  void reset();
}
