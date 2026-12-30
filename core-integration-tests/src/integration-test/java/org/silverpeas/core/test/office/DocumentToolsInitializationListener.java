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

package org.silverpeas.core.test.office;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import org.silverpeas.core.initialization.Initialization;
import org.silverpeas.core.initialization.SilverpeasServiceInitialization;

import java.util.Set;
import java.util.function.Predicate;

/**
 * Initializes, once for the whole suite, the services wrapping the external tools used to convert
 * and to render documents: the office suite, ImageMagick, pdf2swf and pdf2json. They are released
 * when the suite is undeployed. The tests must not release them themselves, as they are shared by
 * all the tests of the suite.
 * <p>
 * This listener is declared in the web.xml of the archive deployed for the integration tests.
 * </p>
 */
public class DocumentToolsInitializationListener implements ServletContextListener {

  private static final Set<String> DOCUMENT_TOOLS =
      Set.of("Im4javaManager", "SwfToolManager", "JsonPdfToolManager");

  private static final Predicate<Initialization> FILTER = i -> {
    String name = i.getClass().getSimpleName();
    return name.contains("OfficeService") || DOCUMENT_TOOLS.stream().anyMatch(name::startsWith);
  };

  @Override
  public void contextInitialized(final ServletContextEvent sce) {
    SilverpeasServiceInitialization.start(FILTER);
  }

  @Override
  public void contextDestroyed(final ServletContextEvent sce) {
    SilverpeasServiceInitialization.stop(FILTER);
  }
}
