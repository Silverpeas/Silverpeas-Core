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
package org.silverpeas.core.test.integration;

import org.jboss.arquillian.junit5.ArquillianExtension;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * The execution of an integration test. With Arquillian, the JUnit lifecycle of a test is run
 * twice: on the client side, where the test is only relayed to the container, and within the
 * container, where the test is actually run. The JUnit extensions acting on the state of
 * Silverpeas have to do it only within the container.
 *
 * @author mmoquillon
 */
public final class TestExecution {

  private TestExecution() {
  }

  /**
   * Is the test of the specified context run within the container?
   *
   * @param context the JUnit context of a test.
   * @return true if the test is run within the container, false if it is on the client side.
   */
  public static boolean isInContainer(ExtensionContext context) {
    return context.getConfigurationParameter(ArquillianExtension.RUNNING_INSIDE_ARQUILLIAN)
        .map(Boolean::parseBoolean)
        .orElse(false);
  }
}
