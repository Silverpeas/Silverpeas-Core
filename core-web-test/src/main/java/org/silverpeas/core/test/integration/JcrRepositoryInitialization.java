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

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import org.silverpeas.core.initialization.Initialization;
import org.silverpeas.core.initialization.SilverpeasServiceInitialization;
import org.silverpeas.core.jcr.util.SilverpeasJCRIndexation;
import org.silverpeas.core.jcr.util.SilverpeasJCRSchemaRegister;
import org.silverpeas.kernel.util.SystemWrapper;

import java.util.function.Predicate;

/**
 * Initializes the JCR repository used by the integration tests, at the deployment of their
 * archive. The repository is an in-memory Oak repository configured by the
 * {@code silverpeas-oak.properties} resource; it is emptied after each test modifying the data.
 *
 * @author mmoquillon
 * @see org.silverpeas.core.test.integration.data.ContentRepositories
 */
public class JcrRepositoryInitialization implements ServletContextListener {

  private static final String JCR_CONFIG = "classpath:/silverpeas-oak.properties";
  private static final Predicate<Initialization> JCR_SCHEMA_REGISTER =
      i -> i.getClass().getSimpleName().contains("SilverpeasJCRSchemaRegister");

  @Override
  public void contextInitialized(final ServletContextEvent event) {
    SystemWrapper systemWrapper = SystemWrapper.getInstance();
    systemWrapper.setProperty("jcr.home", MavenBuild.getBuildDirectory().resolve("jcr").toString());
    systemWrapper.setProperty("jcr.conf", JCR_CONFIG);

    new SilverpeasJCRSchemaRegister().register();
    SilverpeasJCRIndexation.get().initialize();
  }

  @Override
  public void contextDestroyed(final ServletContextEvent event) {
    SilverpeasServiceInitialization.stop(JCR_SCHEMA_REGISTER);
  }
}
